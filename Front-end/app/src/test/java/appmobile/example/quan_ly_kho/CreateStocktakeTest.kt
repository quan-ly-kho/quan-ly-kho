package appmobile.example.quan_ly_kho

import appmobile.example.quan_ly_kho.data.model.stocktake.CreateStocktakeRequest
import appmobile.example.quan_ly_kho.data.remote.ApiService
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import appmobile.example.quan_ly_kho.ui.features.stocktake.CategoryScopeItem
import appmobile.example.quan_ly_kho.ui.features.stocktake.StaffItem
import appmobile.example.quan_ly_kho.ui.features.stocktake.StocktakeViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class StocktakeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockApiService: ApiService

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockApiService = mockk(relaxed = true)

        mockkObject(RetrofitClient)
        every { RetrofitClient.apiService } returns mockApiService

        // Mặc định init {} gọi fetchSessions() -> trả rỗng để không ảnh hưởng test tạo kỳ
        coEvery { mockApiService.getStocktakeSessions(any()) } returns Response.success(emptyList())
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    // ---------------------------------------------------------
    // 1. Nhập dữ liệu trên Form tạo kỳ kiểm kho (ST-4.01.6)
    // ---------------------------------------------------------
    @Test
    fun formInputs_updateCreateFormStateCorrectly() = runTest {
        val viewModel = StocktakeViewModel()
        val staff = StaffItem(id = 5, name = "Nguyễn Văn A")
        val category = CategoryScopeItem(id = 2, label = "Đồ uống")

        viewModel.onStaffSelected(staff)
        viewModel.onCategorySelected(category)
        viewModel.onNoteChanged("  Kiểm tra kệ A1  ")

        val form = viewModel.createFormState.value
        assertEquals(staff, form.selectedStaff)
        assertEquals(category, form.selectedCategory)
        assertEquals("  Kiểm tra kệ A1  ", form.note)
    }

    // ---------------------------------------------------------
    // 2. Tạo kỳ kiểm kho thành công: trim note, gửi đúng payload
    // ---------------------------------------------------------
    @Test
    fun submitCreateSession_success_sendsTrimmedPayloadAndSetsSuccess() = runTest {
        coEvery { mockApiService.createStocktakeSession(any()) } returns
                Response.success(mockk(relaxed = true))

        val viewModel = StocktakeViewModel()
        advanceUntilIdle()

        viewModel.onStaffSelected(StaffItem(id = 5, name = "Thủ kho A"))
        viewModel.onCategorySelected(CategoryScopeItem(id = 1, label = "Đồ uống"))
        viewModel.onNoteChanged("  Ghi chú test  ")

        viewModel.submitCreateSession()
        advanceUntilIdle()

        val form = viewModel.createFormState.value
        assertFalse(form.isSubmitting)
        assertTrue(form.isCreatedSuccess)
        assertNull(form.errorMessage)

        coVerify(exactly = 1) {
            mockApiService.createStocktakeSession(
                match<CreateStocktakeRequest> { req ->
                    req.name == null &&
                            req.assignedTo == 5 &&
                            req.categoryId == 1 &&
                            req.note == "Ghi chú test"
                }
            )
        }
    }

    // ---------------------------------------------------------
    // 3. Note toàn khoảng trắng -> gửi note = null lên server
    // ---------------------------------------------------------
    @Test
    fun submitCreateSession_whenNoteIsBlank_sendsNullNote() = runTest {
        coEvery { mockApiService.createStocktakeSession(any()) } returns
                Response.success(mockk(relaxed = true))

        val viewModel = StocktakeViewModel()
        advanceUntilIdle()

        viewModel.onNoteChanged("     ")
        viewModel.submitCreateSession()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            mockApiService.createStocktakeSession(
                match<CreateStocktakeRequest> { req -> req.note == null }
            )
        }
    }

    // ---------------------------------------------------------
    // 4. Lỗi 403 (Không phải Quản lý) -> hiện đúng thông báo quyền
    // ---------------------------------------------------------
    @Test
    fun submitCreateSession_forbidden403_showsPermissionError() = runTest {
        coEvery { mockApiService.createStocktakeSession(any()) } returns
                Response.error(403, "".toResponseBody())

        val viewModel = StocktakeViewModel()
        advanceUntilIdle()

        viewModel.submitCreateSession()
        advanceUntilIdle()

        val form = viewModel.createFormState.value
        assertFalse(form.isSubmitting)
        assertFalse(form.isCreatedSuccess)
        assertEquals(
            "Bạn không có quyền tạo kỳ kiểm kho (chỉ dành cho Quản lý).",
            form.errorMessage
        )
    }

    // ---------------------------------------------------------
    // 5. Lỗi 400 (Phạm vi rỗng / dữ liệu sai) -> hiện đúng lỗi 400
    // ---------------------------------------------------------
    @Test
    fun submitCreateSession_badRequest400_showsInvalidScopeError() = runTest {
        coEvery { mockApiService.createStocktakeSession(any()) } returns
                Response.error(400, "".toResponseBody())

        val viewModel = StocktakeViewModel()
        advanceUntilIdle()

        viewModel.submitCreateSession()
        advanceUntilIdle()

        val form = viewModel.createFormState.value
        assertFalse(form.isSubmitting)
        assertFalse(form.isCreatedSuccess)
        assertEquals(
            "Dữ liệu không hợp lệ hoặc không có sản phẩm trong phạm vi kiểm kê.",
            form.errorMessage
        )
    }

    // ---------------------------------------------------------
    // 6. Lỗi mạng (IOException) -> tắt loading, báo lỗi kết nối
    // ---------------------------------------------------------
    @Test
    fun submitCreateSession_networkException_stopsLoadingAndShowsError() = runTest {
        coEvery { mockApiService.createStocktakeSession(any()) } throws
                IOException("Mất kết nối")

        val viewModel = StocktakeViewModel()
        advanceUntilIdle()

        viewModel.submitCreateSession()
        advanceUntilIdle()

        val form = viewModel.createFormState.value
        assertFalse(form.isSubmitting)
        assertFalse(form.isCreatedSuccess)
        assertTrue(form.errorMessage?.startsWith("Lỗi kết nối:") == true)
    }

    // ---------------------------------------------------------
    // 7. Reset cờ sự kiện một lần sau khi hiển thị Snackbar / điều hướng
    // ---------------------------------------------------------
    @Test
    fun consumeEvents_clearsSuccessAndErrorFlags() = runTest {
        coEvery { mockApiService.createStocktakeSession(any()) } returns
                Response.success(mockk(relaxed = true))

        val viewModel = StocktakeViewModel()
        advanceUntilIdle()

        viewModel.submitCreateSession()
        advanceUntilIdle()
        assertTrue(viewModel.createFormState.value.isCreatedSuccess)

        viewModel.consumeSuccessEvent()
        assertFalse(viewModel.createFormState.value.isCreatedSuccess)

        viewModel.consumeErrorEvent()
        assertNull(viewModel.createFormState.value.errorMessage)
    }
}