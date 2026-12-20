package appmobile.example.quan_ly_kho

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import appmobile.example.quan_ly_kho.ui.features.stocktake.StocktakeListUiState
import appmobile.example.quan_ly_kho.ui.features.stocktake.StocktakeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AutoTest cho US-4.01 - Tạo kỳ kiểm kho.
 * Chỉ chạy trên database TEST.
 */
@RunWith(AndroidJUnit4::class)
class StocktakeAutomationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    companion object {

        private const val ADMIN_EMAIL = "thuy.tran@megamart.vn"
        private const val ADMIN_PASSWORD = "123"
    }

    private fun hasText(
        text: String,
        useUnmergedTree: Boolean = false
    ): Boolean =
        composeTestRule.onAllNodesWithText(
            text = text,
            substring = false,
            useUnmergedTree = useUnmergedTree
        ).fetchSemanticsNodes().isNotEmpty()

    /**
     * Đăng nhập nếu chưa có phiên và mở màn hình Quản lý kiểm kho.
     */
    private fun loginAndOpenStocktakeList() {
        composeTestRule.waitForIdle()

        if (hasText("Số điện thoại / Email")) {
            assertTrue(
                "Hãy thay ADMIN_EMAIL và ADMIN_PASSWORD bằng tài khoản Admin TEST.",
                !ADMIN_EMAIL.startsWith("REPLACE_") &&
                        !ADMIN_PASSWORD.startsWith("REPLACE_")
            )

            composeTestRule
                .onNodeWithText("Số điện thoại / Email")
                .performTextInput(ADMIN_EMAIL)

            composeTestRule
                .onNodeWithText("Mật khẩu")
                .performTextInput(ADMIN_PASSWORD)

            composeTestRule
                .onNodeWithText("ĐĂNG NHẬP")
                .performClick()
        }

        composeTestRule.waitUntil(30000) {
            hasText("QUẢN LÝ KIỂM KHO") ||
                    hasText("Kiểm kho", useUnmergedTree = true)
        }

        if (!hasText("QUẢN LÝ KIỂM KHO")) {
            composeTestRule
                .onAllNodesWithText(
                    text = "Kiểm kho",
                    substring = false,
                    useUnmergedTree = true
                )
                .onFirst()
                .performClick()
        }

        composeTestRule.waitUntil(30000) {
            hasText("QUẢN LÝ KIỂM KHO")
        }
    }

    /**
     * Lấy ViewModel được MainNavigation sử dụng.
     */
    private fun getStocktakeViewModel(): StocktakeViewModel {
        lateinit var result: StocktakeViewModel

        composeTestRule.runOnUiThread {
            result = ViewModelProvider(composeTestRule.activity)
                .get(StocktakeViewModel::class.java)
        }

        return result
    }

    /**
     * Đợi API danh sách hoàn tất và trả về Success.
     */
    private fun waitForListSuccess(
        viewModel: StocktakeViewModel,
        timeoutMillis: Long = 30000
    ): StocktakeListUiState.Success {

        composeTestRule.waitUntil(timeoutMillis) {
            viewModel.listUiState.value !is StocktakeListUiState.Loading
        }

        val state = viewModel.listUiState.value

        assertTrue(
            "Không tải được danh sách kỳ kiểm kho: $state",
            state is StocktakeListUiState.Success
        )

        return state as StocktakeListUiState.Success
    }

    /**
     * Mở Form và đợi API nhân viên, danh mục tải xong.
     */
    private fun openCreateForm(): StocktakeViewModel {
        val viewModel = getStocktakeViewModel()

        waitForListSuccess(viewModel)

        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO MỚI")
            .assertExists()
            .assertIsEnabled()
            .performClick()

        composeTestRule.waitUntil(30000) {
            val form = viewModel.createFormState.value

            hasText("Mã kỳ kiểm kho (Tự động tạo)") &&
                    form.staffOptions.isNotEmpty() &&
                    form.categoryOptions.size > 1
        }

        return viewModel
    }

    private fun currentListCount(
        viewModel: StocktakeViewModel
    ): Int {
        return waitForListSuccess(viewModel).sessions.size
    }

    /**
     * Đợi danh sách tăng đúng số lượng sau khi tạo kỳ.
     */
    private fun waitForNewSessionCount(
        viewModel: StocktakeViewModel,
        expectedCount: Int
    ) {
        composeTestRule.waitUntil(40000) {
            val state = viewModel.listUiState.value

            state is StocktakeListUiState.Success &&
                    state.sessions.size == expectedCount
        }

        assertEquals(
            expectedCount,
            currentListCount(viewModel)
        )
    }

    private fun waitForStocktakeListScreen() {
        composeTestRule.waitUntil(20000) {
            hasText("QUẢN LÝ KIỂM KHO")
        }
    }

    // =========================================================
    // AT_US401_001_002: Mở màn hình danh sách và tải dữ liệu
    // =========================================================

    @Test
    fun AT_US401_001_002_openStocktakeListAndLoadData() {
        loginAndOpenStocktakeList()

        composeTestRule
            .onNodeWithText("QUẢN LÝ KIỂM KHO")
            .assertExists()

        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO MỚI")
            .assertExists()
            .assertIsEnabled()

        composeTestRule
            .onNodeWithText("Trạng thái: Tất cả")
            .assertExists()

        val sessions = waitForListSuccess(
            getStocktakeViewModel()
        ).sessions

        assertTrue(
            "Database TEST cần có ít nhất một kỳ kiểm kho.",
            sessions.isNotEmpty()
        )
    }

    // =========================================================
    // AT_US401_004: Thông tin hiển thị trên thẻ kỳ kiểm kho
    // =========================================================

    @Test
    fun AT_US401_004_sessionCardDisplaysCorrectInformation() {
        loginAndOpenStocktakeList()

        val sessions = waitForListSuccess(
            getStocktakeViewModel()
        ).sessions

        assertTrue(
            "Database TEST cần có ít nhất một kỳ kiểm kho.",
            sessions.isNotEmpty()
        )

        val item = sessions.first()

        composeTestRule
            .onNodeWithText(
                "Mã kỳ: ${item.code}",
                useUnmergedTree = true
            )
            .assertExists()

        composeTestRule
            .onNodeWithText(
                "Tên đợt: ${item.name}",
                useUnmergedTree = true
            )
            .assertExists()

        composeTestRule
            .onNodeWithText(
                "Người phụ trách: ${item.assignedToName ?: "Chưa phân công"}",
                useUnmergedTree = true
            )
            .assertExists()

        composeTestRule
            .onNodeWithText(
                "Ngày tạo: ${item.createdAt.take(10)} • ${item.totalItems} mặt hàng",
                useUnmergedTree = true
            )
            .assertExists()
    }

    // =========================================================
    // AT_US401_005_006_007: Lọc Tất cả, Đang kiểm và Đã chốt
    // =========================================================

    @Test
    fun AT_US401_005_006_007_filterSessionsByStatus() {
        loginAndOpenStocktakeList()

        val viewModel = getStocktakeViewModel()

        assertTrue(
            "Cần có dữ liệu để kiểm tra bộ lọc.",
            currentListCount(viewModel) > 0
        )

        // Chọn trạng thái Đang kiểm.
        composeTestRule
            .onNodeWithText("Trạng thái: Tất cả")
            .performClick()

        composeTestRule
            .onAllNodesWithText(
                "Đang kiểm",
                substring = false,
                useUnmergedTree = true
            )
            .onLast()
            .performClick()

        composeTestRule.waitUntil(30000) {
            val state = viewModel.listUiState.value

            state is StocktakeListUiState.Success &&
                    state.sessions.isNotEmpty() &&
                    state.sessions.all {
                        it.status.equals("Open", ignoreCase = true)
                    }
        }

        val openSessions =
            (viewModel.listUiState.value as StocktakeListUiState.Success).sessions

        // Chọn trạng thái Đã chốt.
        composeTestRule
            .onNodeWithText("Trạng thái: Đang kiểm")
            .performClick()

        composeTestRule
            .onAllNodesWithText(
                "Đã chốt",
                substring = false,
                useUnmergedTree = true
            )
            .onLast()
            .performClick()

        composeTestRule.waitUntil(30000) {
            val state = viewModel.listUiState.value

            state is StocktakeListUiState.Success &&
                    state.sessions.isNotEmpty() &&
                    state.sessions.all {
                        it.status.equals("Closed", ignoreCase = true)
                    }
        }

        val closedSessions =
            (viewModel.listUiState.value as StocktakeListUiState.Success).sessions

        // Trở về trạng thái Tất cả.
        composeTestRule
            .onNodeWithText("Trạng thái: Đã chốt")
            .performClick()

        composeTestRule
            .onAllNodesWithText(
                "Tất cả",
                substring = false,
                useUnmergedTree = true
            )
            .onLast()
            .performClick()

        composeTestRule.waitUntil(30000) {
            val state = viewModel.listUiState.value

            state is StocktakeListUiState.Success &&
                    state.sessions.size >=
                    openSessions.size + closedSessions.size
        }
    }

    // =========================================================
    // AT_US401_008: Admin có thể nhấn nút tạo kỳ kiểm kho
    // =========================================================

    @Test
    fun AT_US401_008_adminCanOpenCreateStocktake() {
        loginAndOpenStocktakeList()

        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO MỚI")
            .assertExists()
            .assertIsEnabled()
    }

    // =========================================================
    // AT_US401_009_011_012_013_014:
    // Form, mã kỳ, phạm vi và người phụ trách
    // =========================================================

    @Test
    fun AT_US401_009_011_012_013_014_createFormLoadsDefaultData() {
        loginAndOpenStocktakeList()

        val viewModel = openCreateForm()

        composeTestRule.waitUntil(30000) {
            Regex("KK-\\d{8}-\\d{2,}")
                .matches(viewModel.createFormState.value.code)
        }

        val form = viewModel.createFormState.value

        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO MỚI")
            .assertExists()

        composeTestRule
            .onNodeWithText("Mã kỳ kiểm kho (Tự động tạo)")
            .assertExists()

        composeTestRule
            .onNodeWithText("Giao cho Thủ kho phụ trách *")
            .assertExists()

        composeTestRule
            .onNodeWithText("Phạm vi kiểm kê *")
            .assertExists()

        composeTestRule
            .onNodeWithText("Ghi chú")
            .assertExists()

        composeTestRule
            .onNodeWithText("HỦY")
            .assertExists()

        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO")
            .assertExists()
            .assertIsEnabled()

        assertTrue(
            "Mã kỳ không đúng định dạng: ${form.code}",
            Regex("KK-\\d{8}-\\d{2,}").matches(form.code)
        )

        assertTrue(
            "Danh sách nhân viên hoạt động đang trống.",
            form.staffOptions.isNotEmpty()
        )

        assertEquals(
            form.staffOptions.first(),
            form.selectedStaff
        )

        assertTrue(
            "Danh sách phạm vi kiểm kê đang trống.",
            form.categoryOptions.size > 1
        )

        assertEquals("Toàn bộ kho", form.categoryOptions.first().label)
        assertEquals(null, form.categoryOptions.first().id)
        assertEquals("Toàn bộ kho", form.selectedCategory.label)
        assertEquals(null, form.selectedCategory.id)
    }

    // =========================================================
    // AT_US401_010: Hủy Form không tạo thêm kỳ kiểm kho
    // =========================================================

    @Test
    fun AT_US401_010_cancelCreateFormDoesNotCreateSession() {
        loginAndOpenStocktakeList()

        val viewModel = getStocktakeViewModel()
        val beforeCount = currentListCount(viewModel)

        openCreateForm()

        composeTestRule
            .onNode(hasSetTextAction())
            .performTextInput("US401_AUTO_CANCEL")

        composeTestRule
            .onNodeWithText("HỦY")
            .performClick()

        waitForStocktakeListScreen()

        assertEquals(
            "Hủy Form không được làm tăng số kỳ kiểm kho.",
            beforeCount,
            currentListCount(viewModel)
        )
    }

    // =========================================================
    // AT_US401_015: Tạo kỳ với ghi chú có khoảng trắng đầu/cuối
    // =========================================================

    @Test
    fun AT_US401_015_createSessionWithNote() {
        loginAndOpenStocktakeList()

        val viewModel = getStocktakeViewModel()
        val beforeCount = currentListCount(viewModel)

        openCreateForm()

        val note = "US401_AUTO_TC015_${System.currentTimeMillis()}"

        composeTestRule
            .onNode(hasSetTextAction())
            .performTextInput("   $note   ")

        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO")
            .performClick()

        waitForNewSessionCount(
            viewModel,
            beforeCount + 1
        )

        waitForStocktakeListScreen()
    }

    // =========================================================
    // AT_US401_016: Tạo kỳ khi ghi chú để trống
    // =========================================================

    @Test
    fun AT_US401_016_createSessionWithBlankNote() {
        loginAndOpenStocktakeList()

        val viewModel = getStocktakeViewModel()
        val beforeCount = currentListCount(viewModel)

        openCreateForm()

        // Không nhập nội dung vào ô Ghi chú.
        composeTestRule
            .onNodeWithText("TẠO KỲ KIỂM KHO")
            .performClick()

        waitForNewSessionCount(
            viewModel,
            beforeCount + 1
        )

        waitForStocktakeListScreen()
    }

    // =========================================================
    // AT_US401_017: Mở lại Form sau khi hủy thì dữ liệu được reset
    // =========================================================

    @Test
    fun AT_US401_017_reopenFormResetsValuesAfterCancel() {
        loginAndOpenStocktakeList()

        val viewModel = openCreateForm()
        val firstForm = viewModel.createFormState.value

        assertTrue(
            "Cần ít nhất hai phạm vi để kiểm tra reset.",
            firstForm.categoryOptions.size > 1
        )

        // Đổi ghi chú và phạm vi trước khi hủy Form.
        composeTestRule.runOnUiThread {
            viewModel.onNoteChanged("US401_AUTO_TC017_RESET")
            viewModel.onCategorySelected(firstForm.categoryOptions.last())
        }

        assertEquals(
            "US401_AUTO_TC017_RESET",
            viewModel.createFormState.value.note
        )

        assertEquals(
            firstForm.categoryOptions.last(),
            viewModel.createFormState.value.selectedCategory
        )

        composeTestRule
            .onNodeWithText("HỦY")
            .performClick()

        waitForStocktakeListScreen()

        // Mở lại Form và kiểm tra dữ liệu đã được đặt về mặc định.
        val reopenedViewModel = openCreateForm()
        val reopenedForm = reopenedViewModel.createFormState.value

        assertEquals(
            "Ghi chú phải được xóa khi mở lại Form.",
            "",
            reopenedForm.note
        )

        assertEquals(
            "Toàn bộ kho",
            reopenedForm.selectedCategory.label
        )

        assertEquals(
            null,
            reopenedForm.selectedCategory.id
        )

        assertTrue(
            "Danh sách nhân viên phải được tải lại.",
            reopenedForm.staffOptions.isNotEmpty()
        )

        assertEquals(
            reopenedForm.staffOptions.first(),
            reopenedForm.selectedStaff
        )
    }
}