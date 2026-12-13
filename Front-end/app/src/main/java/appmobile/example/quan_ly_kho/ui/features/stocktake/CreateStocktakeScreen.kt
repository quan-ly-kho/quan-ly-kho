package appmobile.example.quan_ly_kho.ui.features.stocktake



import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateStocktakeScreen(
    viewModel: StocktakeViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.createFormState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var staffExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isCreatedSuccess) {
        if (uiState.isCreatedSuccess) {
            snackbarHostState.showSnackbar("Tạo đợt kiểm kho thành công")
            viewModel.consumeSuccessEvent()
            onBackClick()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeErrorEvent()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "TẠO KỲ KIỂM KHO MỚI",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        enabled = !uiState.isSubmitting
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBackClick,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("HỦY")
                }

                Button(
                    onClick = { viewModel.submitCreateSession() },
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = "TẠO KỲ KIỂM KHO",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "THÔNG TIN CHUNG",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = uiState.code,
                onValueChange = {},
                label = { Text("Mã kỳ kiểm kho (Tự động tạo)") },
                enabled = false,
                trailingIcon = {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth()
            )

            // 1. Ô CHỌN THỦ KHO PHỤ TRÁCH
            ExposedDropdownMenuBox(
                expanded = staffExpanded,
                onExpandedChange = {
                    if (!uiState.isSubmitting) staffExpanded = !staffExpanded
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = uiState.selectedStaff?.name ?: "Chọn thủ kho phụ trách",
                    onValueChange = {},
                    readOnly = true,
                    enabled = !uiState.isSubmitting,
                    label = { Text("Giao cho Thủ kho phụ trách *") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = staffExpanded)
                    },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = staffExpanded,
                    onDismissRequest = { staffExpanded = false }
                ) {
                    if (uiState.staffOptions.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Không có danh sách nhân sự") },
                            onClick = { staffExpanded = false },
                            enabled = false
                        )
                    } else {
                        uiState.staffOptions.forEach { staff ->
                            DropdownMenuItem(
                                text = { Text(staff.name) },
                                onClick = {
                                    viewModel.onStaffSelected(staff)
                                    staffExpanded = false
                                }
                            )
                        }
                    }
                }
            }

// 2. Ô CHỌN PHẠM VI KIỂM KÊ
            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = {
                    if (!uiState.isSubmitting) categoryExpanded = !categoryExpanded
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = uiState.selectedCategory.label,
                    onValueChange = {},
                    readOnly = true,
                    enabled = !uiState.isSubmitting,
                    label = { Text("Phạm vi kiểm kê *") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)

                    },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false }
                ) {
                    uiState.categoryOptions.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.label) },
                            onClick = {
                                viewModel.onCategorySelected(category)
                                categoryExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.note,
                onValueChange = { viewModel.onNoteChanged(it) },
                enabled = !uiState.isSubmitting,
                label = { Text("Ghi chú") },
                placeholder = { Text("Nhập ghi chú hoặc yêu cầu...") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Info, contentDescription = null)
                    Text(
                        text = "Mã kỳ kiểm kho được tạo tự động và không thể thay đổi.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}