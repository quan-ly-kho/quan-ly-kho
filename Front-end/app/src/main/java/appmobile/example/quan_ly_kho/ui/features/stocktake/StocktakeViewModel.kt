package appmobile.example.quan_ly_kho.ui.features.stocktake

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.stocktake.CreateStocktakeRequest
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeSessionItem
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import appmobile.example.quan_ly_kho.data.model.UserInfoResponse
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeItemQtyInput
import appmobile.example.quan_ly_kho.data.model.stocktake.UpdateStocktakeQtyRequest

data class StaffItem(
    val id: Int,
    val name: String
)

data class CategoryScopeItem(
    val id: Int?,
    val label: String
)

data class CreateStocktakeFormState(
    val code: String = "Tự động tạo",
    val staffOptions: List<StaffItem> = emptyList(),
    val selectedStaff: StaffItem? = null,
    val categoryOptions: List<CategoryScopeItem> = listOf(CategoryScopeItem(null, "Toàn bộ kho")),
    val selectedCategory: CategoryScopeItem = CategoryScopeItem(null, "Toàn bộ kho"),
    val note: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val isCreatedSuccess: Boolean = false
)

sealed interface StocktakeListUiState {
    object Loading : StocktakeListUiState
    data class Success(val sessions: List<StocktakeSessionItem>) : StocktakeListUiState
    data class Error(val message: String) : StocktakeListUiState
}

data class StocktakeDetailUiItem(
    val detailId: Int,
    val productId: Int,
    val sku: String,
    val productName: String,
    val barcode: String,
    val unit: String,
    val expectedQty: Int,
    val actualQty: Int?, // null = chưa nhập
    val note: String = ""
) {
    val difference: Int?
        get() = actualQty?.let { it - expectedQty }
}

data class StocktakeCountUiState(
    val isLoading: Boolean = false,
    val sessionId: Int = 0,
    val code: String = "",
    val name: String = "",
    val status: String = "Open",
    val items: List<StocktakeDetailUiItem> = emptyList(),
    val isSavingDraft: Boolean = false,
    val isCompleting: Boolean = false,
    val highlightedProductId: Int? = null,
    val scrollToIndex: Int? = null,
    val snackbarMessage: String? = null,
    val isCompletedSuccess: Boolean = false
) {
    val isReadOnly: Boolean
        get() = !status.equals("Open", ignoreCase = true)

    val countedCount: Int
        get() = items.count { it.actualQty != null }
}

class StocktakeViewModel : ViewModel() {

    private val _listUiState = MutableStateFlow<StocktakeListUiState>(StocktakeListUiState.Loading)
    val listUiState: StateFlow<StocktakeListUiState> = _listUiState

    private val _createFormState = MutableStateFlow(CreateStocktakeFormState())
    val createFormState: StateFlow<CreateStocktakeFormState> = _createFormState

    private var currentStatusFilter: String = "Tất cả"

    init {
        fetchSessions()
    }

    fun fetchSessions(statusLabel: String = currentStatusFilter) {
        currentStatusFilter = statusLabel
        val statusParam = when (statusLabel) {
            "Đang kiểm" -> "Open"
            "Đã chốt" -> "Closed"
            else -> null
        }

        viewModelScope.launch {
            _listUiState.value = StocktakeListUiState.Loading
            try {
                val response = RetrofitClient.apiService.getStocktakeSessions(status = statusParam)
                if (response.isSuccessful && response.body() != null) {
                    _listUiState.value = StocktakeListUiState.Success(response.body()!!)
                } else {
                    val errMsg = response.errorBody()?.string()?.takeIf { it.isNotBlank() }
                        ?: "Không thể tải danh sách kỳ kiểm kho (${response.code()})"
                    _listUiState.value = StocktakeListUiState.Error(errMsg)
                }
            } catch (e: Exception) {
                _listUiState.value =
                    StocktakeListUiState.Error("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }

    fun openCreateForm() {
        _createFormState.value = CreateStocktakeFormState(
            code = "Tự động tạo",
            staffOptions = emptyList(),
            selectedStaff = null,
            categoryOptions = listOf(CategoryScopeItem(null, "Toàn bộ kho")),
            selectedCategory = CategoryScopeItem(null, "Toàn bộ kho"),
            note = "",
            isSubmitting = false,
            errorMessage = null,
            isCreatedSuccess = false
        )

        // 1. Lấy mã kỳ kiểm kho tiếp theo
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getNextStocktakeCode()
                if (response.isSuccessful && response.body() != null) {
                    _createFormState.value = _createFormState.value.copy(
                        code = response.body()!!.code
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 2. Lấy danh sách danh mục sản phẩm cho "Phạm vi kiểm kê"
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getCategories()
                val rawCategories = response.body()?.data.orEmpty()
                if (response.isSuccessful && rawCategories.isNotEmpty()) {
                    val mappedCategories = rawCategories.map { cat ->
                        CategoryScopeItem(
                            id = cat.categoryId,
                            label = cat.categoryName
                        )
                    }
                    _createFormState.value = _createFormState.value.copy(
                        categoryOptions = listOf(
                            CategoryScopeItem(null, "Toàn bộ kho")
                        ) + mappedCategories
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 3. Lấy danh sách Thủ kho từ API
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getUsers()
                val rawUsers = response.body()?.data.orEmpty()
                if (response.isSuccessful) {
                    val mappedStaffs = rawUsers
                        .filter { it.status }
                        .map { user ->
                            StaffItem(
                                id = user.userID,
                                name = user.fullName
                            )
                        }
                    _createFormState.value = _createFormState.value.copy(
                        staffOptions = mappedStaffs,
                        selectedStaff = mappedStaffs.firstOrNull()
                    )
                } else {
                    _createFormState.value = _createFormState.value.copy(
                        errorMessage = "Không thể tải danh sách thủ kho (${response.code()})"
                    )
                }
            } catch (e: Exception) {
                _createFormState.value = _createFormState.value.copy(
                    errorMessage = "Lỗi kết nối khi tải danh sách thủ kho: ${e.localizedMessage}"
                )
            }
        }
    } // <-- Đóng hàm openCreateForm() tại đây

    fun onStaffSelected(staff: StaffItem) {
        _createFormState.value = _createFormState.value.copy(selectedStaff = staff)
    }

    fun onCategorySelected(category: CategoryScopeItem) {
        _createFormState.value = _createFormState.value.copy(selectedCategory = category)
    }

    fun onNoteChanged(note: String) {
        _createFormState.value = _createFormState.value.copy(note = note)
    }

    fun submitCreateSession() {
        val current = _createFormState.value
        if (current.isSubmitting) return

        viewModelScope.launch {
            _createFormState.value = current.copy(isSubmitting = true, errorMessage = null)
            try {
                val request = CreateStocktakeRequest(
                    name = null,
                    assignedTo = current.selectedStaff?.id,
                    categoryId = current.selectedCategory.id,
                    note = current.note.trim().ifBlank { null }
                )
                val response = RetrofitClient.apiService.createStocktakeSession(request)
                if (response.isSuccessful) {
                    _createFormState.value = _createFormState.value.copy(
                        isSubmitting = false,
                        isCreatedSuccess = true
                    )
                    fetchSessions(currentStatusFilter)
                } else {
                    val msg = when (response.code()) {
                        403 -> "Bạn không có quyền tạo kỳ kiểm kho (chỉ dành cho Quản lý)."
                        400 -> "Dữ liệu không hợp lệ hoặc không có sản phẩm trong phạm vi kiểm kê."
                        else -> "Không thể tạo kỳ kiểm kho (${response.code()})."
                    }
                    _createFormState.value = _createFormState.value.copy(
                        isSubmitting = false,
                        errorMessage = msg
                    )
                }
            } catch (e: Exception) {
                _createFormState.value = _createFormState.value.copy(
                    isSubmitting = false,
                    errorMessage = "Lỗi kết nối: ${e.localizedMessage}"
                )
            }
        }
    }

    fun consumeSuccessEvent() {
        _createFormState.value = _createFormState.value.copy(isCreatedSuccess = false)
    }

    fun consumeErrorEvent() {
        _createFormState.value = _createFormState.value.copy(errorMessage = null)
    }

    // ===================== US-4.02 =====================
    private val _countUiState = MutableStateFlow(StocktakeCountUiState())
    val countUiState: StateFlow<StocktakeCountUiState> = _countUiState

    fun loadSessionDetails(sessionId: Int) {
        viewModelScope.launch {
            _countUiState.value = StocktakeCountUiState(isLoading = true, sessionId = sessionId)
            try {
                val response = RetrofitClient.apiService.getStocktakeSessionDetails(sessionId)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    _countUiState.value = StocktakeCountUiState(
                        isLoading = false,
                        sessionId = body.sessionId,
                        code = body.code,
                        name = body.name,
                        status = body.status,
                        items = body.items.map {
                            StocktakeDetailUiItem(
                                detailId = it.detailId,
                                productId = it.productId,
                                sku = it.sku,
                                productName = it.productName,
                                barcode = it.barcode,
                                unit = it.unit,
                                expectedQty = it.expectedQty,
                                actualQty = it.actualQty,
                                note = it.note.orEmpty()
                            )
                        }
                    )
                } else {
                    _countUiState.value = _countUiState.value.copy(
                        isLoading = false,
                        snackbarMessage = "Không thể tải chi tiết kỳ kiểm kho (${response.code()})"
                    )
                }
            } catch (e: Exception) {
                _countUiState.value = _countUiState.value.copy(
                    isLoading = false,
                    snackbarMessage = "Lỗi kết nối: ${e.localizedMessage}"
                )
            }
        }
    }

    fun updateItemActualQty(productId: Int, newQty: Int?) {
        val current = _countUiState.value
        if (current.isReadOnly) return
        val sanitized = newQty?.coerceAtLeast(0)
        _countUiState.value = current.copy(
            items = current.items.map {
                if (it.productId == productId) it.copy(actualQty = sanitized) else it
            }
        )
    }

    fun incrementItemQty(productId: Int) {
        val item = _countUiState.value.items.find { it.productId == productId } ?: return
        val nextVal = (item.actualQty ?: 0) + 1
        updateItemActualQty(productId, nextVal)
    }

    fun decrementItemQty(productId: Int) {
        val item = _countUiState.value.items.find { it.productId == productId } ?: return
        val currentVal = item.actualQty ?: 0
        if (currentVal > 0) {
            updateItemActualQty(productId, currentVal - 1)
        } else if (item.actualQty == null) {
            updateItemActualQty(productId, 0)
        }
    }

    // ST-4.02.6: Tìm mặt hàng theo mã vạch quét từ Camera và kích hoạt cuộn tới đúng vị trí
    fun onBarcodeScanned(scannedCode: String) {
        val trimmed = scannedCode.trim()
        if (trimmed.isBlank()) return
        val current = _countUiState.value
        val index = current.items.indexOfFirst {
            it.barcode.equals(trimmed, ignoreCase = true) || it.sku.equals(trimmed, ignoreCase = true)
        }
        if (index >= 0) {
            val matched = current.items[index]
            _countUiState.value = current.copy(
                highlightedProductId = matched.productId,
                scrollToIndex = index,
                snackbarMessage = "Đã tìm thấy: ${matched.productName} (${matched.sku})"
            )
        } else {
            _countUiState.value = current.copy(
                snackbarMessage = "Mã vạch '$trimmed' không thuộc kỳ kiểm kho này."
            )
        }
    }

    fun consumeScrollEvent() {
        _countUiState.value = _countUiState.value.copy(scrollToIndex = null)
    }

    fun consumeCountSnackbar() {
        _countUiState.value = _countUiState.value.copy(snackbarMessage = null)
    }

    fun consumeCompletedEvent() {
        _countUiState.value = _countUiState.value.copy(isCompletedSuccess = false)
    }

    // ST-4.02.7: Lưu nháp số lượng đếm thực tế
    fun saveDraftQuantities() {
        val current = _countUiState.value
        if (current.isReadOnly || current.isSavingDraft || current.isCompleting) return

        val countedItems = current.items.filter { it.actualQty != null }
        if (countedItems.isEmpty()) {
            _countUiState.value = current.copy(
                snackbarMessage = "Vui lòng nhập số lượng thực tế cho ít nhất 1 sản phẩm trước khi lưu nháp."
            )
            return
        }

        viewModelScope.launch {
            _countUiState.value = current.copy(isSavingDraft = true)
            try {
                val request = UpdateStocktakeQtyRequest(
                    items = countedItems.map {
                        StocktakeItemQtyInput(
                            productId = it.productId,
                            actualQty = it.actualQty!!,
                            note = it.note.ifBlank { null }
                        )
                    }
                )
                val response = RetrofitClient.apiService.updateStocktakeActualQty(current.sessionId, request)
                if (response.isSuccessful) {
                    _countUiState.value = _countUiState.value.copy(
                        isSavingDraft = false,
                        snackbarMessage = response.body()?.message ?: "Đã lưu nháp số lượng kiểm kê thành công."
                    )
                } else {
                    _countUiState.value = _countUiState.value.copy(
                        isSavingDraft = false,
                        snackbarMessage = "Lưu nháp thất bại (${response.code()})."
                    )
                }
            } catch (e: Exception) {
                _countUiState.value = _countUiState.value.copy(
                    isSavingDraft = false,
                    snackbarMessage = "Lỗi kết nối: ${e.localizedMessage}"
                )
            }
        }
    }

    // ST-4.02.7: Lưu toàn bộ số lượng hiện tại và chốt phiếu kiểm kê
    fun submitCompleteStocktake() {
        val current = _countUiState.value
        if (current.isReadOnly || current.isSavingDraft || current.isCompleting) return

        val uncounted = current.items.filter { it.actualQty == null }
        if (uncounted.isNotEmpty()) {
            _countUiState.value = current.copy(
                snackbarMessage = "Còn ${uncounted.size} sản phẩm chưa nhập số lượng đếm thực tế!"
            )
            return
        }

        viewModelScope.launch {
            _countUiState.value = current.copy(isCompleting = true)
            try {
                // 1. Đồng bộ lưu tất cả số lượng lên server trước khi chốt
                val saveReq = UpdateStocktakeQtyRequest(
                    items = current.items.map {
                        StocktakeItemQtyInput(
                            productId = it.productId,
                            actualQty = it.actualQty!!,
                            note = it.note.ifBlank { null }
                        )
                    }
                )
                val saveRes = RetrofitClient.apiService.updateStocktakeActualQty(current.sessionId, saveReq)
                if (!saveRes.isSuccessful) {
                    _countUiState.value = _countUiState.value.copy(
                        isCompleting = false,
                        snackbarMessage = "Không thể đồng bộ dữ liệu trước khi chốt (${saveRes.code()})."
                    )
                    return@launch
                }

                // 2. Gọi API chốt phiếu /complete
                val completeRes = RetrofitClient.apiService.completeStocktakeSession(current.sessionId)
                if (completeRes.isSuccessful) {
                    _countUiState.value = _countUiState.value.copy(
                        isCompleting = false,
                        status = "Closed",
                        isCompletedSuccess = true,
                        snackbarMessage = completeRes.body()?.message ?: "Gửi kết quả kiểm kê thành công."
                    )
                    fetchSessions(currentStatusFilter)
                } else {
                    _countUiState.value = _countUiState.value.copy(
                        isCompleting = false,
                        snackbarMessage = "Chốt phiếu thất bại (${completeRes.code()})."
                    )
                }
            } catch (e: Exception) {
                _countUiState.value = _countUiState.value.copy(
                    isCompleting = false,
                    snackbarMessage = "Lỗi kết nối: ${e.localizedMessage}"
                )
            }
        }
    }
}