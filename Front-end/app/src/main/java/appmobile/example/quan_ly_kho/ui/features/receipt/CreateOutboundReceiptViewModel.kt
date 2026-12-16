package appmobile.example.quan_ly_kho.ui.features.receipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.receipt.CreateInventoryReceiptRequest
import appmobile.example.quan_ly_kho.data.model.receipt.CreateReceiptDetailRequest
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import appmobile.example.quan_ly_kho.ui.features.product.ContinuousScanStatus
import kotlinx.coroutines.flow.asStateFlow
data class OutboundCartItem(
    val productId: Int,
    val productName: String,
    val sku: String,
    val unit: String,
    val availableStock: Int,
    val exportQuantity: Int
) {
    val isOverStock: Boolean
        get() = exportQuantity > availableStock
    val isInvalidQty: Boolean
        get() = exportQuantity <= 0
}
data class ManualProductOption(
    val id: Int,
    val name: String,
    val sku: String,
    val unit: String = "Cái",
    val stockQuantity: Int,
    val sellingPrice: Double
)
sealed interface OutboundReceiptUiState {
    object Idle : OutboundReceiptUiState
    object Loading : OutboundReceiptUiState
    data class Success(
        val message: String,
        val createdInfo: CreatedOutboundInfo
    ) : OutboundReceiptUiState
    data class Error(val message: String) : OutboundReceiptUiState
}
data class CreatedOutboundInfo(
    val receiptCode: String,
    val destinationArea: String,
    val note: String,
    val totalQuantity: Int
)


class CreateOutboundReceiptViewModel : ViewModel() {

    // Danh sách Khu vực / Quầy kệ nhận hàng theo thiết kế siêu thị
    val shelfAreas = listOf(
        "Kệ A1 - Sữa & Chế phẩm",
        "Kệ A2 - Thực phẩm khô & Mì gói",
        "Quầy B1 - Đồ uống & Giải khát",
        "Kệ B2 - Bánh kẹo & Đồ ăn vặt",
        "Quầy C1 - Thực phẩm tươi sống",
        "Kệ D1 - Hóa mỹ phẩm & Gia dụng"
    )

    // Mã phiếu hiển thị xem trước theo định dạng PXK-yyyyMMdd-001
    val previewReceiptCode: String = run {
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
        "PXK-$dateStr-001"
    }

    private val _selectedArea = MutableStateFlow(shelfAreas.first())
    val selectedArea: StateFlow<String> = _selectedArea

    private val _note = MutableStateFlow("")
    val note: StateFlow<String> = _note

    private val _cartItems = MutableStateFlow<List<OutboundCartItem>>(emptyList())
    val cartItems: StateFlow<List<OutboundCartItem>> = _cartItems

    private val _uiState = MutableStateFlow<OutboundReceiptUiState>(OutboundReceiptUiState.Idle)
    val uiState: StateFlow<OutboundReceiptUiState> = _uiState

    private val _scanFeedback = MutableStateFlow<String?>(null)
    val scanFeedback: StateFlow<String?> = _scanFeedback
//------------them +chonsp
private val _availableProducts = MutableStateFlow<List<ManualProductOption>>(emptyList())
    val availableProducts: StateFlow<List<ManualProductOption>> = _availableProducts.asStateFlow()

    private val _isLoadingProducts = MutableStateFlow(false)
    val isLoadingProducts: StateFlow<Boolean> = _isLoadingProducts.asStateFlow()

    private val _manualSearchQuery = MutableStateFlow("")
    val manualSearchQuery: StateFlow<String> = _manualSearchQuery.asStateFlow()
    private val _scanStatus = MutableStateFlow<ContinuousScanStatus>(ContinuousScanStatus.Idle)
    val scanStatus: StateFlow<ContinuousScanStatus> = _scanStatus.asStateFlow()

    private val _isScanningBarcode = MutableStateFlow(false)
    val isScanningBarcode: StateFlow<Boolean> = _isScanningBarcode.asStateFlow()
    fun updateManualSearchQuery(query: String) {
        _manualSearchQuery.value = query
    }

    fun loadAvailableProducts(forceRefresh: Boolean = false) {
        if (_isLoadingProducts.value) return
        if (!forceRefresh && _availableProducts.value.isNotEmpty()) return

        viewModelScope.launch {
            _isLoadingProducts.value = true
            try {
                val response = RetrofitClient.apiService.getProducts()
                if (response.isSuccessful && response.body()?.success == true) {
                    val items = response.body()?.data?.items ?: emptyList()
                    _availableProducts.value = items.map { p ->
                        ManualProductOption(
                            id = p.id,
                            name = p.name,
                            sku = p.sku,
                            unit = p.unit?.takeIf { it.isNotBlank() } ?: "Cái",
                            stockQuantity = p.stock,
                            sellingPrice = p.price
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoadingProducts.value = false
            }
        }
    }

    fun onManualProductSelected(option: ManualProductOption) {
        addOrIncrementProduct(
            productId = option.id,
            productName = option.name,
            sku = option.sku,
            unit = option.unit,
            availableStock = option.stockQuantity
        )
    }
    fun selectArea(area: String) {
        _selectedArea.value = area
    }

    fun updateNote(text: String) {
        _note.value = text
    }

    fun clearScanFeedback() {
        _scanFeedback.value = null
    }

    fun addOrIncrementProduct(
        productId: Int,
        productName: String,
        sku: String,
        unit: String,
        availableStock: Int
    ) {
        if (availableStock <= 0) {
            _scanFeedback.value = "Sản phẩm '$productName' đã hết hàng trong kho (Tồn: 0)!"
            return
        }

        _cartItems.update { currentList ->
            val existingIndex = currentList.indexOfFirst { it.productId == productId }
            if (existingIndex >= 0) {
                val existing = currentList[existingIndex]
                val nextQty = existing.exportQuantity + 1
                if (nextQty > existing.availableStock) {
                    _scanFeedback.value = "Vượt tồn kho: '$productName' chỉ còn ${existing.availableStock} $unit!"
                } else {
                    _scanFeedback.value = "Đã tăng '$productName' lên $nextQty $unit"
                }
                currentList.toMutableList().apply {
                    this[existingIndex] = existing.copy(exportQuantity = nextQty)
                }
            } else {
                _scanFeedback.value = "Đã thêm '$productName' vào phiếu xuất"
                currentList + OutboundCartItem(
                    productId = productId,
                    productName = productName,
                    sku = sku,
                    unit = unit,
                    availableStock = availableStock,
                    exportQuantity = 1
                )
            }
        }
    }

    fun addProductByBarcode(barcode: String) {
        val cleanCode = barcode.trim()
        if (cleanCode.isEmpty()) return

        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getProductByBarcode(cleanCode)
                if (response.isSuccessful && response.body() != null) {
                    val product = response.body()!!
                    addOrIncrementProduct(
                        productId = product.id,
                        productName = product.name,
                        sku = product.sku,
                        unit = product.unit ?: "Cái",
                        availableStock = product.stock
                    )
                } else {
                    _scanFeedback.value = "Không tìm thấy sản phẩm có mã: $cleanCode"
                }
            } catch (e: Exception) {
                _scanFeedback.value = "Lỗi kết nối khi quét mã: ${e.localizedMessage}"
            }
        }
    }

    fun updateItemQuantity(productId: Int, newQuantity: Int) {
        _cartItems.update { list ->
            list.map { item ->
                if (item.productId == productId) {
                    item.copy(exportQuantity = newQuantity.coerceAtLeast(0))
                } else {
                    item
                }
            }
        }
    }

    fun removeItem(productId: Int) {
        _cartItems.update { list -> list.filterNot { it.productId == productId } }
    }

    fun submitOutboundReceipt() {
        val area = _selectedArea.value.trim()
        val items = _cartItems.value

        if (area.isEmpty()) {
            _uiState.value = OutboundReceiptUiState.Error("Vui lòng chọn Khu vực / Quầy kệ nhận!")
            return
        }
        if (items.isEmpty()) {
            _uiState.value = OutboundReceiptUiState.Error("Vui lòng quét ít nhất 1 sản phẩm cần xuất!")
            return
        }
        val invalidItem = items.firstOrNull { it.isInvalidQty || it.isOverStock }
        if (invalidItem != null) {
            val msg = if (invalidItem.isInvalidQty) {
                "Số lượng xuất của '${invalidItem.productName}' phải lớn hơn 0!"
            } else {
                "Sản phẩm '${invalidItem.productName}' vượt tồn kho khả dụng (${invalidItem.exportQuantity}/${invalidItem.availableStock})!"
            }
            _uiState.value = OutboundReceiptUiState.Error(msg)
            return
        }

        viewModelScope.launch {
            _uiState.value = OutboundReceiptUiState.Loading
            try {
                val request = CreateInventoryReceiptRequest(
                    receiptType = "OUTBOUND",
                    supplierId = null,
                    destinationLocation = area,
                    note = _note.value.trim().ifEmpty { null },
                    details = items.map {
                        CreateReceiptDetailRequest(
                            productId = it.productId,
                            sku = it.sku,
                            quantity = it.exportQuantity
                        )
                    }
                )

                val response = RetrofitClient.apiService.createInventoryReceipt(request)
                if (response.isSuccessful && response.body()?.success == true) {
                    val code = response.body()?.data?.receiptCode ?: previewReceiptCode
                    val totalQty = items.sumOf { it.exportQuantity }
                    _uiState.value = OutboundReceiptUiState.Success(
                        message = "Đã gửi phiếu $code thành công (Chờ duyệt)!",
                        createdInfo = CreatedOutboundInfo(
                            receiptCode = code,
                            destinationArea = area,
                            note = _note.value.trim(),
                            totalQuantity = totalQty
                        )
                    )
                } else {
                    val serverError = response.body()?.message ?: "Gửi phiếu xuất thất bại (${response.code()})"
                    _uiState.value = OutboundReceiptUiState.Error(serverError)
                }
            } catch (e: Exception) {
                _uiState.value = OutboundReceiptUiState.Error("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }

    fun resetState() {
        _uiState.value = OutboundReceiptUiState.Idle
    }
    fun resetForm() {
        _selectedArea.value = shelfAreas.first()
        _note.value = ""
        _cartItems.value = emptyList()
        _manualSearchQuery.value = ""
        _scanFeedback.value = null
        _uiState.value = OutboundReceiptUiState.Idle
    }

    fun resetScanStatus() {
        _scanStatus.value = ContinuousScanStatus.Idle
    }

    fun addProductByBarcodeContinuous(barcode: String) {
        val cleanCode = barcode.trim()
        if (cleanCode.isEmpty() || _isScanningBarcode.value) return

        viewModelScope.launch {
            _isScanningBarcode.value = true
            try {
                val response = RetrofitClient.apiService.getProductByBarcode(cleanCode)
                if (response.isSuccessful && response.body() != null) {
                    val product = response.body()!!
                    if (product.stock <= 0) {
                        _scanStatus.value = ContinuousScanStatus.Error(
                            "Sản phẩm '${product.name}' đã hết tồn kho (Tồn: 0)!"
                        )
                    } else {
                        val alreadyAdded = _cartItems.value.any { it.productId == product.id }
                        if (alreadyAdded) {
                            // Đã quét trước đó -> Không cộng dồn nữa
                            _scanStatus.value = ContinuousScanStatus.Success(
                                "Đã có '${product.name}' trong danh sách (chỉnh số lượng sau khi xong)"
                            )
                        } else {
                            // Chưa có -> Thêm mới với số lượng mặc định = 1
                            addOrIncrementProduct(
                                productId = product.id,
                                productName = product.name,
                                sku = product.sku,
                                unit = product.unit ?: "Cái",
                                availableStock = product.stock
                            )
                            _scanStatus.value = ContinuousScanStatus.Success(
                                "Đã thêm: ${product.name} (${product.sku})"
                            )
                        }
                    }
                } else {
                    _scanStatus.value = ContinuousScanStatus.Error(
                        "Mã vạch '$cleanCode' không tồn tại hoặc không hợp lệ!"
                    )
                }
            } catch (e: Exception) {
                _scanStatus.value = ContinuousScanStatus.Error(
                    "Lỗi tra cứu mã '$cleanCode': ${e.localizedMessage ?: "Lỗi mạng"}"
                )
            } finally {
                _isScanningBarcode.value = false
            }
        }
    }

}