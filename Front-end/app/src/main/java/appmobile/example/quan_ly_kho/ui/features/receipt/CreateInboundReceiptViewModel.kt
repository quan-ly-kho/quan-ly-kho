package appmobile.example.quan_ly_kho.ui.features.receipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.receipt.CreateInventoryReceiptRequest
import appmobile.example.quan_ly_kho.data.model.receipt.CreateReceiptDetailRequest
import appmobile.example.quan_ly_kho.data.model.receipt.InventoryReceiptResponse
import appmobile.example.quan_ly_kho.data.model.supplier.SupplierResponse
import appmobile.example.quan_ly_kho.data.remote.ApiService
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import appmobile.example.quan_ly_kho.ui.features.product.ContinuousScanStatus
data class InboundReceiptItemState(
    val productId: Int,
    val sku: String,
    val productName: String,
    val unit: String? = null,
    val availableStock: Int = 0,
    val quantity: Int = 1,
    val unitPrice: Double = 0.0,
    val expiryDate: String? = null
) {
    val lineTotal: Double
        get() = quantity * unitPrice
}

sealed interface CreateInboundUiState {
    object Idle : CreateInboundUiState
    object Loading : CreateInboundUiState
    data class Success(val receipt: InventoryReceiptResponse) : CreateInboundUiState
    data class Error(val message: String) : CreateInboundUiState
}

class CreateInboundReceiptViewModel(
    private val apiService: ApiService = RetrofitClient.apiService,
    autoLoad: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow<CreateInboundUiState>(CreateInboundUiState.Idle)
    val uiState: StateFlow<CreateInboundUiState> = _uiState.asStateFlow()

    private val _suppliers = MutableStateFlow<List<SupplierResponse>>(emptyList())
    val suppliers: StateFlow<List<SupplierResponse>> = _suppliers.asStateFlow()

    private val _availableProducts = MutableStateFlow<List<ProductResponse>>(emptyList())
    val availableProducts: StateFlow<List<ProductResponse>> = _availableProducts.asStateFlow()

    private val _isLoadingOptions = MutableStateFlow(false)
    val isLoadingOptions: StateFlow<Boolean> = _isLoadingOptions.asStateFlow()

    private val _selectedSupplier = MutableStateFlow<SupplierResponse?>(null)
    val selectedSupplier: StateFlow<SupplierResponse?> = _selectedSupplier.asStateFlow()

    private val _destinationLocation = MutableStateFlow("")
    val destinationLocation: StateFlow<String> = _destinationLocation.asStateFlow()

    private val _note = MutableStateFlow("")
    val note: StateFlow<String> = _note.asStateFlow()

    private val _receiptCodes = MutableStateFlow<Map<String, String>>(emptyMap())
    val receiptCodes: StateFlow<Map<String, String>> = _receiptCodes.asStateFlow()

    private val _selectedItems = MutableStateFlow<List<InboundReceiptItemState>>(emptyList())
    val selectedItems: StateFlow<List<InboundReceiptItemState>> = _selectedItems.asStateFlow()

    private val _scanStatus = MutableStateFlow<ContinuousScanStatus>(ContinuousScanStatus.Idle)
    val scanStatus: StateFlow<ContinuousScanStatus> = _scanStatus.asStateFlow()

    private val _isScanningBarcode = MutableStateFlow(false)
    val isScanningBarcode: StateFlow<Boolean> = _isScanningBarcode.asStateFlow()
    init {
        if (autoLoad) {
            loadInitialData()
        }
    }

    fun loadInitialData() {
        viewModelScope.launch {
            _isLoadingOptions.value = true
            try {
                val suppliersRes = apiService.getSuppliers()
                if (suppliersRes.isSuccessful && suppliersRes.body()?.success == true) {
                    _suppliers.value = suppliersRes.body()?.data ?: emptyList()
                }

                val productsRes = apiService.getProducts()
                if (productsRes.isSuccessful && productsRes.body()?.success == true) {
                    _availableProducts.value = productsRes.body()?.data?.items ?: emptyList()
                }
            } catch (e: Exception) {
                _uiState.value = CreateInboundUiState.Error(
                    "Không thể tải danh sách nhà cung cấp hoặc sản phẩm: ${e.localizedMessage ?: "Lỗi mạng"}"
                )
            } finally {
                _isLoadingOptions.value = false
            }
        }
    }

    fun refreshProducts() {
        viewModelScope.launch {
            _isLoadingOptions.value = true
            try {
                val response = apiService.getProducts()
                if (response.isSuccessful && response.body()?.success == true) {
                    _availableProducts.value = response.body()?.data?.items ?: emptyList()
                } else {
                    _uiState.value = CreateInboundUiState.Error(
                        response.body()?.message?.ifBlank { null }
                            ?: "Không thể tải danh sách sản phẩm"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = CreateInboundUiState.Error(
                    "Không thể tải danh sách sản phẩm: ${e.localizedMessage ?: "Lỗi mạng"}"
                )
            } finally {
                _isLoadingOptions.value = false
            }
        }
    }

    fun loadNextReceiptCode(receiptType: String) {
        viewModelScope.launch {
            try {
                val response = apiService.getNextReceiptCode(receiptType)
                val code = response.body()?.data
                if (response.isSuccessful && response.body()?.success == true && !code.isNullOrBlank()) {
                    _receiptCodes.update { it + (receiptType to code) }
                } else {
                    _uiState.value = CreateInboundUiState.Error(
                        response.body()?.message?.ifBlank { null }
                            ?: "Không thể tải mã phiếu tiếp theo"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = CreateInboundUiState.Error(
                    "Không thể tải mã phiếu tiếp theo: ${e.localizedMessage ?: "Lỗi mạng"}"
                )
            }
        }
    }

    fun selectSupplier(supplier: SupplierResponse) {
        _selectedSupplier.value = supplier
    }

    fun updateDestinationLocation(location: String) {
        _destinationLocation.value = location
    }

    fun updateNote(newNote: String) {
        _note.value = newNote
    }

    /**
     * ST-3.01.6: Thêm sản phẩm hoặc cộng dồn số lượng nếu sản phẩm đã có trong danh sách nhập.
     */
    fun addOrAccumulateProduct(
        product: ProductResponse,
        quantityToAdd: Int = 1,
        unitPrice: Double? = null,
        expiryDate: String? = null
    ) {
        if (quantityToAdd <= 0) return

        _selectedItems.update { currentList ->
            val existingIndex = currentList.indexOfFirst { it.productId == product.id }
            if (existingIndex >= 0) {
                currentList.mapIndexed { index, item ->
                    if (index == existingIndex) {
                        item.copy(
                            quantity = item.quantity + quantityToAdd,
                            unitPrice = unitPrice ?: item.unitPrice,
                            expiryDate = expiryDate ?: item.expiryDate
                        )
                    } else {
                        item
                    }
                }
            } else {
                currentList + InboundReceiptItemState(
                    productId = product.id,
                    sku = product.sku,
                    productName = product.name,
                    unit = product.unit,
                    availableStock = product.stock,
                    quantity = quantityToAdd,
                    unitPrice = unitPrice ?: product.importPrice,
                    expiryDate = expiryDate
                )
            }
        }
    }

    fun incrementItemQuantity(productId: Int) {
        _selectedItems.update { list ->
            list.map { item ->
                if (item.productId == productId) item.copy(quantity = item.quantity + 1) else item
            }
        }
    }

    fun decrementItemQuantity(productId: Int) {
        _selectedItems.update { list ->
            list.mapNotNull { item ->
                if (item.productId == productId) {
                    if (item.quantity > 1) item.copy(quantity = item.quantity - 1) else null
                } else {
                    item
                }
            }
        }
    }

    fun updateItemQuantity(productId: Int, quantity: Int) {
        if (quantity <= 0) {
            removeItem(productId)
            return
        }
        _selectedItems.update { list ->
            list.map { item ->
                if (item.productId == productId) item.copy(quantity = quantity) else item
            }
        }
    }

    fun updateItemUnitPrice(productId: Int, unitPrice: Double) {
        if (unitPrice < 0) return
        _selectedItems.update { list ->
            list.map { item ->
                if (item.productId == productId) item.copy(unitPrice = unitPrice) else item
            }
        }
    }

    fun updateItemExpiryDate(productId: Int, expiryDate: String?) {
        _selectedItems.update { list ->
            list.map { item ->
                if (item.productId == productId) {
                    item.copy(expiryDate = expiryDate?.trim()?.ifBlank { null })
                } else {
                    item
                }
            }
        }
    }

    fun removeItem(productId: Int) {
        _selectedItems.update { list ->
            list.filterNot { it.productId == productId }
        }
    }

    fun submitInboundReceipt() {
        val supplier = _selectedSupplier.value
        if (supplier == null) {
            _uiState.value = CreateInboundUiState.Error("Vui lòng chọn nhà cung cấp!")
            return
        }

        val items = _selectedItems.value
        if (items.isEmpty()) {
            _uiState.value = CreateInboundUiState.Error("Vui lòng chọn ít nhất 1 sản phẩm để nhập kho!")
            return
        }

        val invalidItem = items.firstOrNull { it.quantity <= 0 }
        if (invalidItem != null) {
            _uiState.value = CreateInboundUiState.Error("Số lượng của '${invalidItem.productName}' phải lớn hơn 0!")
            return
        }

        val invalidPriceItem = items.firstOrNull { it.unitPrice <= 0 || !it.unitPrice.isFinite() }
        if (invalidPriceItem != null) {
            _uiState.value = CreateInboundUiState.Error(
                "Đơn giá nhập của '${invalidPriceItem.productName}' phải lớn hơn 0!"
            )
            return
        }

        val invalidExpiryItem = items.firstOrNull { item ->
            val expiryDate = item.expiryDate?.trim().orEmpty()
            expiryDate.isNotEmpty() && !isValidExpiryDate(expiryDate)
        }
        if (invalidExpiryItem != null) {
            _uiState.value = CreateInboundUiState.Error(
                "Hạn sử dụng của '${invalidExpiryItem.productName}' phải đúng định dạng YYYY-MM-DD và không được là ngày đã qua!"
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = CreateInboundUiState.Loading
            try {
                val request = CreateInventoryReceiptRequest(
                    receiptType = "INBOUND",
                    supplierId = supplier.supplierId,
                    destinationLocation = _destinationLocation.value.trim().ifBlank { null },
                    note = _note.value.trim().ifBlank { null },
                    details = items.map { item ->
                        CreateReceiptDetailRequest(
                            productId = item.productId,
                            sku = item.sku,
                            quantity = item.quantity,
                            unitPrice = item.unitPrice,
                            expiryDate = item.expiryDate
                        )
                    }
                )

                val response = apiService.createInventoryReceipt(request)
                if (response.isSuccessful && response.body()?.success == true && response.body()?.data != null) {
                    _uiState.value = CreateInboundUiState.Success(response.body()!!.data!!)
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMsg = try {
                        if (!errorBody.isNullOrBlank()) {
                            JSONObject(errorBody).optString("message", "Tạo phiếu nhập kho thất bại!")
                        } else {
                            response.body()?.message?.ifBlank { null } ?: "Tạo phiếu nhập kho thất bại!"
                        }
                    } catch (e: Exception) {
                        "Tạo phiếu nhập kho thất bại (HTTP ${response.code()})"
                    }
                    _uiState.value = CreateInboundUiState.Error(errorMsg)
                }
            } catch (e: Exception) {
                _uiState.value = CreateInboundUiState.Error(
                    "Lỗi kết nối mạng: ${e.localizedMessage ?: "Không xác định"}"
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.value = CreateInboundUiState.Idle
    }

    fun resetForm() {
        _selectedSupplier.value = null
        _destinationLocation.value = ""
        _note.value = ""
        _selectedItems.value = emptyList()
        _uiState.value = CreateInboundUiState.Idle
    }

    private fun isValidExpiryDate(value: String): Boolean =
        validateExpiryDateInput(value) == null

    fun resetScanStatus() {
        _scanStatus.value = ContinuousScanStatus.Idle
    }

    fun addProductByBarcodeContinuous(barcode: String) {
        val cleanCode = barcode.trim()
        if (cleanCode.isEmpty() || _isScanningBarcode.value) return

        viewModelScope.launch {
            _isScanningBarcode.value = true
            try {
                val response = apiService.getProductByBarcode(cleanCode)
                if (response.isSuccessful && response.body() != null) {
                    val product = response.body()!!
                    val alreadyAdded = _selectedItems.value.any { it.productId == product.id }
                    if (alreadyAdded) {
                        _scanStatus.value = ContinuousScanStatus.Success(
                            "Đã có '${product.name}' trong danh sách (chỉnh số lượng sau khi xong)"
                        )
                    } else {
                        addOrAccumulateProduct(product, quantityToAdd = 1)
                        _scanStatus.value = ContinuousScanStatus.Success(
                            "Đã thêm: ${product.name} (${product.sku})"
                        )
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

/**
 * Kiểm tra định dạng hạn sử dụng ngay khi người dùng nhập.
 * Trả về thông báo lỗi nếu không hợp lệ, hoặc `null` nếu hợp lệ (hoặc để trống).
 */
internal fun validateExpiryDateInput(value: String): String? {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return null

    if (!Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(trimmed)) {
        return "Sai định dạng! Vui lòng nhập YYYY-MM-DD (VD: 2027-12-31)"
    }

    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        isLenient = false
    }
    val position = ParsePosition(0)
    val parsedDate = formatter.parse(trimmed, position)
    if (parsedDate == null || position.index != trimmed.length) {
        return "Ngày không tồn tại! Vui lòng kiểm tra lại tháng/ngày."
    }

    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time
    if (parsedDate.before(today)) {
        return "Hạn sử dụng không được là ngày đã qua!"
    }

    return null
}