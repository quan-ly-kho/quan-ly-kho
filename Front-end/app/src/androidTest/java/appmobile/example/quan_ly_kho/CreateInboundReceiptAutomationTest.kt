package appmobile.example.quan_ly_kho

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CreateInboundReceiptAutomationTest {

    private fun pauseForObservation(ms: Long = 1000L) {
        if (ms > 0) Thread.sleep(ms)
    }

    @get:Rule(order = 0)
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun dismissSystemDialogsIfAny() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val closeButton = device.findObject(UiSelector().textContains("Close app"))
        if (closeButton.exists()) {
            closeButton.click()
        }
    }

    // =========================================================================
    // HÀM DÙNG CHUNG (HELPERS)
    // =========================================================================

    private fun navigateToCreateInboundReceiptScreen() {
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            val hasLogin = composeTestRule
                .onAllNodesWithText("ĐĂNG NHẬP", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
            val hasTransactionsTab = composeTestRule
                .onAllNodesWithText("Giao dịch", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
            hasLogin || hasTransactionsTab
        }
        pauseForObservation(600L)

        val isAtLoginScreen = composeTestRule
            .onAllNodesWithText("ĐĂNG NHẬP", substring = true, ignoreCase = true)
            .fetchSemanticsNodes().isNotEmpty()

        if (isAtLoginScreen) {
            composeTestRule.onNodeWithText("Số điện thoại / Email", substring = true)
                .performTextInput("dang.nguyen@megamart.vn")
            pauseForObservation(400L)
            composeTestRule.onNodeWithText("Mật khẩu", substring = true)
                .performTextInput("123")
            pauseForObservation(400L)

            Espresso.closeSoftKeyboard()
            pauseForObservation(300L)

            composeTestRule.onNode(
                hasText("ĐĂNG NHẬP", ignoreCase = true) and hasClickAction()
            ).performClick()
        }

        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("Giao dịch", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation(600L)

        composeTestRule.onAllNodesWithText("Giao dịch", useUnmergedTree = true)
            .onFirst()
            .performClick()
        pauseForObservation(800L)

        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule
                .onAllNodesWithText("+ Tạo phiếu nhập", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("+ Tạo phiếu nhập", substring = true)
            .performClick()

        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("TẠO PHIẾU NHẬP / XUẤT KHO")
                .fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation(800L)
    }

    /**
     * Chọn Nhà cung cấp đầu tiên có trong dropdown (hoặc theo tên nếu truyền vào)
     */
    private fun selectSupplier(preferredName: String? = null) {
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("dropdown_supplier"))
        composeTestRule.onNodeWithTag("dropdown_supplier")
            .performClick()
        pauseForObservation(800L)

        if (preferredName != null &&
            composeTestRule.onAllNodesWithText(preferredName, substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        ) {
            composeTestRule.onAllNodesWithText(preferredName, substring = true, ignoreCase = true, useUnmergedTree = true)
                .onLast()
                .performClick()
        } else {
            composeTestRule.onAllNodesWithText("SĐT:", substring = true, useUnmergedTree = true)
                .onFirst()
                .performClick()
        }
        pauseForObservation(600L)
    }

    /**
     * Mở popup Chọn SP và chọn sản phẩm theo từ khóa (hoặc chọn item thứ index trong danh sách thật từ DB)
     */
    private fun openProductPickerDialog() {
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("btn_open_product_picker"))
        pauseForObservation(300L)

        composeTestRule.onNodeWithTag("btn_open_product_picker")
            .performClick()
        pauseForObservation(800L)

        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule
                .onAllNodesWithText("Chọn sản phẩm nhập kho")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun addProductFromPopup(searchKeyword: String? = null, itemIndex: Int = 0) {
        openProductPickerDialog()

        if (!searchKeyword.isNullOrBlank()) {
            composeTestRule.onNodeWithTag("input_search_product_dialog")
                .performTextReplacement(searchKeyword)
            pauseForObservation(800L)
        }

        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule
                .onAllNodesWithTag("item_product_picker")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onAllNodesWithTag("item_product_picker")[itemIndex]
            .performClick()
        pauseForObservation(800L)
    }

    private fun clickSubmitReceipt() {
        Espresso.closeSoftKeyboard()
        pauseForObservation(300L)
        composeTestRule.onNodeWithTag("btn_submit_receipt")
            .performClick()
    }

    // =========================================================================
    // NHÓM 1: HIỂN THỊ MẶC ĐỊNH, UI/UX & ĐỒNG BỘ DỮ LIỆU (TC-01 -> TC-06)
    // =========================================================================

    @Test
    fun tc01_defaultDisplayAndReadOnlyFields() {
        navigateToCreateInboundReceiptScreen()

        composeTestRule.onNodeWithText("Phiếu Nhập Kho").assertIsDisplayed()
        composeTestRule.onNodeWithText("PNK-", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Nguyễn Hải Đăng", substring = true).assertIsDisplayed()

        composeTestRule.onAllNodesWithText("PNK-", substring = true)
            .onFirst()
            .assert(!hasSetTextAction())
    }

    @Test
    fun tc03_supplierDropdownLoadAndSelection() {
        navigateToCreateInboundReceiptScreen()

        composeTestRule.onNodeWithText("Chọn nhà cung cấp").assertIsDisplayed()
        selectSupplier("Vinamilk")
        composeTestRule.onNodeWithText("Chọn nhà cung cấp").assertDoesNotExist()
    }

    @Test
    fun tc05_keyboardOverlapWindowInsetsCheck_BUG() {
        navigateToCreateInboundReceiptScreen()
        addProductFromPopup(itemIndex = 0)

        listOf("input_qty", "input_unit_price", "input_expiry_date").forEach { tag ->
            composeTestRule.onNodeWithTag("lazy_column_receipt")
                .performScrollToNode(hasTestTag(tag))
            val field = composeTestRule.onNodeWithTag(tag)
            field.performClick()
            pauseForObservation(800L)
            field.assertIsDisplayed()
        }
    }

    // =========================================================================
    // NHÓM 2: AUTO-FILL GIÁ NHẬP, HAPPY PATH & TÍNH TỔNG TIỀN (TC-07 -> TC-14)
    // =========================================================================

//    @Test
//    fun tc08_productWithZeroImportPriceRequiresManualInput_BUG() {
//        navigateToCreateInboundReceiptScreen()
//        selectSupplier()
//        addProductFromPopup(itemIndex = 0)
//
//        composeTestRule.onNodeWithTag("lazy_column_receipt")
//            .performScrollToNode(hasTestTag("input_unit_price"))
//        composeTestRule.onNodeWithTag("input_unit_price")
//            .performTextReplacement("0")
//        pauseForObservation(500L)
//
//        // Kỳ vọng chặn gửi khi đơn giá = 0 (Sẽ FAIL nếu ViewModel chỉ validate quantity <= 0)
//        clickSubmitReceipt()
//        pauseForObservation(1000L)
//        composeTestRule.onNodeWithText("TẠO PHIẾU NHẬP / XUẤT KHO").assertIsDisplayed()
//    }

    @Test
    fun tc09_createInboundReceiptSingleItem_happyPath() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()
        addProductFromPopup(itemIndex = 0)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_qty"))
        composeTestRule.onNodeWithTag("input_qty").performTextReplacement("10")
        pauseForObservation(400L)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_unit_price"))
        composeTestRule.onNodeWithTag("input_unit_price").performTextReplacement("45000")
        pauseForObservation(400L)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_expiry_date"))
        composeTestRule.onNodeWithTag("input_expiry_date").performTextReplacement("2027-04-15")
        pauseForObservation(400L)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasText("Ví dụ: Hàng giao kèm hóa đơn số 8892", substring = true))
        composeTestRule.onNodeWithText("Ví dụ: Hàng giao kèm hóa đơn số 8892", substring = true)
            .performTextInput("Hàng giao kèm hóa đơn số 8892")
        pauseForObservation(400L)

        clickSubmitReceipt()
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("TẠO PHIẾU NHẬP / XUẤT KHO")
                .fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun tc10_createInboundReceiptMultipleItemsAndTotalCalculation() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()

        // SP 1: SL = 4, Giá = 39000 -> 156,000
        addProductFromPopup(itemIndex = 0)
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_qty"))
        composeTestRule.onAllNodesWithTag("input_qty").onFirst().performTextReplacement("4")
        composeTestRule.onAllNodesWithTag("input_unit_price").onFirst().performTextReplacement("39000")
        pauseForObservation(500L)

        // SP 2: SL = 3, Giá = 10500 -> 31,500
        addProductFromPopup(itemIndex = 1)
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToIndex(5) // Cuộn xuống thẻ sản phẩm thứ 2
        pauseForObservation(400L)
        composeTestRule.onAllNodesWithTag("input_qty").onLast().performTextReplacement("3")
        composeTestRule.onAllNodesWithTag("input_unit_price").onLast().performTextReplacement("10500")
        pauseForObservation(600L)

        // Cuộn LazyColumn tới item tổng kết ở cuối danh sách trước khi assertIsDisplayed()
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasText("Tổng:", substring = true))
        pauseForObservation(400L)

        composeTestRule.onNodeWithText("Tổng: 2 mặt hàng (7 SP)").assertIsDisplayed()
        composeTestRule.onNodeWithText("187,500 đ").assertIsDisplayed()

        clickSubmitReceipt()
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("TẠO PHIẾU NHẬP / XUẤT KHO")
                .fetchSemanticsNodes().isEmpty()
        }
    }

//    @Test
//    fun tc11_continuousBarcodeScannerOpensCameraNotManualDialog_BUG() {
//        navigateToCreateInboundReceiptScreen()
//
//        composeTestRule.onNodeWithTag("lazy_column_receipt")
//            .performScrollToNode(hasTestTag("btn_scan_barcode_receipt"))
//        composeTestRule.onNodeWithTag("btn_scan_barcode_receipt")
//            .performClick()
//        pauseForObservation(800L)
//
//        composeTestRule.onNodeWithText("Chọn sản phẩm nhập kho")
//            .assertDoesNotExist()
//    }
//
//    @Test
//    fun tc12_productPopupDisplaysImportPriceAndSearchWorks_BUG() {
//        navigateToCreateInboundReceiptScreen()
//        openProductPickerDialog()
//
//        composeTestRule.onNodeWithTag("input_search_product_dialog")
//            .performTextReplacement("SKU-")
//        pauseForObservation(800L)
//
//        composeTestRule.onAllNodesWithTag("item_product_picker").onFirst().assertIsDisplayed()
//        composeTestRule.onNodeWithText("Giá nhập", substring = true).assertIsDisplayed()
//    }

    @Test
    fun tc13_selectDuplicateProductAccumulatesQuantity() {
        navigateToCreateInboundReceiptScreen()

        addProductFromPopup(itemIndex = 0)
        addProductFromPopup(itemIndex = 0)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasText("Tổng:", substring = true))
        composeTestRule.onNodeWithText("Tổng: 1 mặt hàng (2 SP)")
            .assertIsDisplayed()
    }

    @Test
    fun tc14_plusMinusAndDeleteButtonsOnProductCard() {
        navigateToCreateInboundReceiptScreen()
        addProductFromPopup(itemIndex = 0)

        // 1. Tăng số lượng -> 2
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("btn_inc_qty"))
        composeTestRule.onNodeWithTag("btn_inc_qty").performClick()
        pauseForObservation(500L)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasText("Tổng:", substring = true))
        composeTestRule.onNodeWithText("Tổng: 1 mặt hàng (2 SP)").assertIsDisplayed()

        // 2. Giảm số lượng -> 1
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("btn_dec_qty"))
        composeTestRule.onNodeWithTag("btn_dec_qty").performClick()
        pauseForObservation(500L)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasText("Tổng:", substring = true))
        composeTestRule.onNodeWithText("Tổng: 1 mặt hàng (1 SP)").assertIsDisplayed()

        // 3. Khi số lượng là 1, bấm giảm -> tự động xóa sản phẩm khỏi danh sách
        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("btn_dec_qty"))
        composeTestRule.onNodeWithTag("btn_dec_qty").performClick()
        pauseForObservation(600L)
        composeTestRule.onAllNodesWithTag("input_qty").assertCountEquals(0)
    }

    // =========================================================================
    // NHÓM 3: VALIDATION DỮ LIỆU ĐẦU VÀO & ĐIỀU HƯỚNG (TC-15 -> TC-25)
    // =========================================================================

    @Test
    fun tc15_validationEmptySupplier() {
        navigateToCreateInboundReceiptScreen()
        addProductFromPopup(itemIndex = 0)

        clickSubmitReceipt()
        pauseForObservation(1000L)

        composeTestRule.onNodeWithText("TẠO PHIẾU NHẬP / XUẤT KHO").assertIsDisplayed()
    }

    @Test
    fun tc16_validationEmptyProductList() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()

        clickSubmitReceipt()
        pauseForObservation(1000L)

        composeTestRule.onNodeWithText("TẠO PHIẾU NHẬP / XUẤT KHO").assertIsDisplayed()
    }

    @Test
    fun tc17_validationQuantityZeroNegativeAndInvalidChars() {
        navigateToCreateInboundReceiptScreen()
        addProductFromPopup(itemIndex = 0)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_qty"))
        val qtyNode = composeTestRule.onNodeWithTag("input_qty")

        qtyNode.performTextReplacement("")
        pauseForObservation(400L)
        qtyNode.performTextReplacement("0")
        pauseForObservation(400L)
        qtyNode.performTextInput("-5abc@#")
        pauseForObservation(500L)

        val currentText = qtyNode.fetchSemanticsNode()
            .config[SemanticsProperties.EditableText].text
        val numericQty = currentText.toIntOrNull() ?: 0
        assert(numericQty > 0) { "Số lượng phải luôn > 0, giá trị hiện tại: $currentText" }
    }

    @Test
    fun tc18_validationUnitPriceEmptyZeroNegativeAndPaste_BUG() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()
        addProductFromPopup(itemIndex = 0)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_unit_price"))
        val priceNode = composeTestRule.onNodeWithTag("input_unit_price")

        priceNode.performTextReplacement("")
        pauseForObservation(500L)
        composeTestRule.onNodeWithText("Thành tiền: 0 đ").assertIsDisplayed()

        priceNode.performTextReplacement("0")
        pauseForObservation(500L)
        clickSubmitReceipt()
        pauseForObservation(1000L)
        composeTestRule.onNodeWithText("TẠO PHIẾU NHẬP / XUẤT KHO").assertIsDisplayed()
    }

    @Test
    fun tc19_validationExpiryDateFormatAndPastDate_BUG() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()
        addProductFromPopup(itemIndex = 0)

        composeTestRule.onNodeWithTag("lazy_column_receipt")
            .performScrollToNode(hasTestTag("input_expiry_date"))
        val hsdNode = composeTestRule.onNodeWithTag("input_expiry_date")

        hsdNode.performTextReplacement("/04/2027")
        pauseForObservation(500L)
        clickSubmitReceipt()
        pauseForObservation(1000L)
        composeTestRule.onNodeWithText("TẠO PHIẾU NHẬP / XUẤT KHO").assertIsDisplayed()

        hsdNode.performTextReplacement("2020-01-01")
        pauseForObservation(500L)
        clickSubmitReceipt()
        pauseForObservation(1000L)
        composeTestRule.onNodeWithText("TẠO PHIẾU NHẬP / XUẤT KHO").assertIsDisplayed()
    }

    @Test
    fun tc20_optionalFieldsEmptyNoteAndExpiryDate_happyPath() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()
        addProductFromPopup(itemIndex = 0)

        clickSubmitReceipt()
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("TẠO PHIẾU NHẬP / XUẤT KHO")
                .fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun tc22_searchNonExistentSkuShowsEmptyMessage() {
        navigateToCreateInboundReceiptScreen()
        openProductPickerDialog()

        composeTestRule.onNodeWithTag("input_search_product_dialog")
            .performTextReplacement("SKU-VF-099")
        pauseForObservation(800L)

        composeTestRule.onNodeWithText("Không tìm thấy sản phẩm phù hợp")
            .assertIsDisplayed()
    }

    @Test
    fun tc23_cancelOrBackWithUnsavedChangesShowsDialogAndResetsState_BUG() {
        navigateToCreateInboundReceiptScreen()
        addProductFromPopup(itemIndex = 0)

        composeTestRule.onNodeWithTag("btn_cancel_receipt")
            .performClick()
        pauseForObservation(800L)

        composeTestRule.onNodeWithText("chưa lưu", substring = true, ignoreCase = true)
            .assertIsDisplayed()
    }

    @Test
    fun tc25_preventDoubleTapDuplicateReceiptSubmission() {
        navigateToCreateInboundReceiptScreen()
        selectSupplier()
        addProductFromPopup(itemIndex = 0)

        Espresso.closeSoftKeyboard()
        pauseForObservation(300L)

        val submitBtn = composeTestRule.onNodeWithTag("btn_submit_receipt")

        submitBtn.performClick()
        try {
            submitBtn.performClick()
        } catch (_: AssertionError) {
        }

        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("TẠO PHIẾU NHẬP / XUẤT KHO")
                .fetchSemanticsNodes().isEmpty()
        }
    }
}