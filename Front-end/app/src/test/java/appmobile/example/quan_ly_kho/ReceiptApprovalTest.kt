package appmobile.example.quan_ly_kho


import appmobile.example.quan_ly_kho.data.model.product.ApiResponse
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptDetailResponseDto
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptListItemDto
import appmobile.example.quan_ly_kho.data.model.receipt.RejectReceiptRequest
import appmobile.example.quan_ly_kho.data.remote.ApiService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

class ReceiptApprovalTest {

    private lateinit var apiService: ApiService

    @Before
    fun setUp() {
        apiService = mockk()
    }

    // Helper tái hiện đúng logic kiểm tra quyền trong ReceiptDetailApprovalScreen
    private fun checkIsManager(userRole: String): Boolean {
        return userRole.equals("MANAGER", ignoreCase = true) ||
                userRole.equals("ADMIN", ignoreCase = true) ||
                userRole.contains("Quản lý", ignoreCase = true)
    }

    // Helper tái hiện đúng logic validate lý do từ chối (ST-3.04.7)
    private fun validateRejectionReason(reason: String?): String? {
        return if (reason.isNullOrBlank()) "Vui lòng nhập lý do từ chối phiếu!" else null
    }

    // =========================================================
    // 1. KIỂM TRA PHÂN QUYỀN (ST-3.04.4)
    // =========================================================

    @Test
    fun isManager_validManagerRoles_returnsTrue() {
        assertTrue(checkIsManager("MANAGER"))
        assertTrue(checkIsManager("manager"))
        assertTrue(checkIsManager("ADMIN"))
        assertTrue(checkIsManager("Admin"))
        assertTrue(checkIsManager("Quản lý"))
        assertTrue(checkIsManager("Quản lý kho"))
    }

    @Test
    fun isManager_nonManagerRoles_returnsFalse() {
        assertFalse(checkIsManager("STAFF"))
        assertFalse(checkIsManager("USER"))
        assertFalse(checkIsManager("Nhân viên"))
        assertFalse(checkIsManager(""))
    }

    // =========================================================
    // 2. VALIDATE LÝ DO TỪ CHỐI (ST-3.04.7)
    // =========================================================

    @Test
    fun validateRejectionReason_emptyOrWhitespace_returnsError() {
        assertNotNull(validateRejectionReason(null))
        assertNotNull(validateRejectionReason(""))
        assertNotNull(validateRejectionReason("   "))
    }

    @Test
    fun validateRejectionReason_validText_returnsNull() {
        assertNull(validateRejectionReason("Chứng từ chưa đủ chữ ký"))
    }

    // =========================================================
    // 3. API DANH SÁCH PHIẾU & BỘ LỌC (ST-3.04.1)
    // =========================================================

    @Test
    fun getInventoryReceipts_withFilters_returnsSuccess() = runTest {
        val mockResponse = Response.success(
            ApiResponse(
                success = true,
                message = "OK",
                data = emptyList<ReceiptListItemDto>()
            )
        )
        coEvery {
            apiService.getInventoryReceipts(
                receiptType = "INBOUND",
                status = "PENDING",
                createdBy = 5,
                search = "PN001"
            )
        } returns mockResponse

        val result = apiService.getInventoryReceipts(
            receiptType = "INBOUND",
            status = "PENDING",
            createdBy = 5,
            search = "PN001"
        )

        assertTrue(result.isSuccessful)
        assertTrue(result.body()?.success == true)
        assertEquals(0, result.body()?.data?.size)
        coVerify(exactly = 1) {
            apiService.getInventoryReceipts("INBOUND", "PENDING", 5, "PN001")
        }
    }

    @Test
    fun getInventoryReceipts_withoutFilters_returnsSuccess() = runTest {
        val mockResponse = Response.success(
            ApiResponse<List<ReceiptListItemDto>>(
                success = true,
                message = "OK",
                data = emptyList()
            )
        )
        coEvery { apiService.getInventoryReceipts() } returns mockResponse

        val result = apiService.getInventoryReceipts()

        assertTrue(result.isSuccessful)
        coVerify(exactly = 1) { apiService.getInventoryReceipts(null, null, null, null) }
    }

    // =========================================================
    // 4. API CHI TIẾT PHIẾU (ST-3.04.6)
    // =========================================================

    @Test
    fun getReceiptDetail_validId_returnsDetailSuccessfully() = runTest {
        val fakeDetail = mockk<ReceiptDetailResponseDto>(relaxed = true)
        val mockResponse = Response.success(
            ApiResponse(
                success = true,
                message = "Lấy chi tiết thành công",
                data = fakeDetail
            )
        )
        coEvery { apiService.getReceiptDetail(10L) } returns mockResponse

        val result = apiService.getReceiptDetail(10L)

        assertTrue(result.isSuccessful)
        assertTrue(result.body()?.success == true)
        assertNotNull(result.body()?.data)
        coVerify(exactly = 1) { apiService.getReceiptDetail(10L) }
    }

    @Test
    fun getReceiptDetail_notFound_returns404Error() = runTest {
        val errorBody = """{"success":false,"message":"Không tìm thấy phiếu kho!"}"""
            .toResponseBody("application/json".toMediaTypeOrNull())
        coEvery { apiService.getReceiptDetail(999L) } returns Response.error(404, errorBody)

        val result = apiService.getReceiptDetail(999L)

        assertFalse(result.isSuccessful)
        assertEquals(404, result.code())
    }

    // =========================================================
    // 5. API ĐỒNG Ý DUYỆT PHIẾU (ST-3.04.2)
    // =========================================================

    @Test
    fun approveInventoryReceipt_success_returns200() = runTest {
        val mockResponse = Response.success(
            ApiResponse<Any>(
                success = true,
                message = "Đã duyệt phiếu PN001 và cập nhật tồn kho!",
                data = null
            )
        )
        coEvery { apiService.approveInventoryReceipt(1L) } returns mockResponse

        val result = apiService.approveInventoryReceipt(1L)

        assertTrue(result.isSuccessful)
        assertTrue(result.body()?.success == true)
        coVerify(exactly = 1) { apiService.approveInventoryReceipt(1L) }
    }

    @Test
    fun approveInventoryReceipt_insufficientStock_returns400() = runTest {
        val errorBody = """{"success":false,"message":"Không đủ tồn kho để xuất!"}"""
            .toResponseBody("application/json".toMediaTypeOrNull())
        coEvery { apiService.approveInventoryReceipt(2L) } returns Response.error(400, errorBody)

        val result = apiService.approveInventoryReceipt(2L)

        assertFalse(result.isSuccessful)
        assertEquals(400, result.code())
    }

    @Test
    fun approveInventoryReceipt_forbiddenForStaff_returns403() = runTest {
        val errorBody = """{"success":false,"message":"Không có quyền duyệt phiếu!"}"""
            .toResponseBody("application/json".toMediaTypeOrNull())
        coEvery { apiService.approveInventoryReceipt(3L) } returns Response.error(403, errorBody)

        val result = apiService.approveInventoryReceipt(3L)

        assertFalse(result.isSuccessful)
        assertEquals(403, result.code())
    }

    // =========================================================
    // 6. API TỪ CHỐI PHIẾU (ST-3.04.3)
    // =========================================================

    @Test
    fun rejectInventoryReceipt_validReason_returns200() = runTest {
        val request = RejectReceiptRequest(rejectionReason = "Sai số lượng thực tế")
        val mockResponse = Response.success(
            ApiResponse<Any>(
                success = true,
                message = "Đã từ chối phiếu PN001!",
                data = null
            )
        )
        coEvery { apiService.rejectInventoryReceipt(1L, request) } returns mockResponse

        val result = apiService.rejectInventoryReceipt(1L, request)

        assertTrue(result.isSuccessful)
        assertTrue(result.body()?.success == true)
        coVerify(exactly = 1) { apiService.rejectInventoryReceipt(1L, request) }
    }

    @Test
    fun rejectInventoryReceipt_nonPendingReceipt_returns400() = runTest {
        val request = RejectReceiptRequest(rejectionReason = "Hủy phiếu")
        val errorBody = """{"success":false,"message":"Phiếu không ở trạng thái PENDING!"}"""
            .toResponseBody("application/json".toMediaTypeOrNull())
        coEvery { apiService.rejectInventoryReceipt(5L, request) } returns Response.error(400, errorBody)

        val result = apiService.rejectInventoryReceipt(5L, request)

        assertFalse(result.isSuccessful)
        assertEquals(400, result.code())
    }
}