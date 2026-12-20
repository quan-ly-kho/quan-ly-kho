
package appmobile.example.quan_ly_kho

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4

import appmobile.example.quan_ly_kho.ui.features.product.ContinuousScanStatus
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateInboundReceiptViewModel
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptViewModel

import kotlinx.coroutines.flow.StateFlow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContinuousBarcodeScanAutomationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    // Đăng nhập và mở màn hình Giao dịch
    private fun loginAndOpenTransactions() {

        // Bước 1: Kiểm tra màn hình đăng nhập
        val isLoginScreen =
            composeTestRule
                .onAllNodesWithText("Số điện thoại / Email")
                .fetchSemanticsNodes()
                .isNotEmpty()

        // Bước 2: Đăng nhập nếu chưa đăng nhập
        if (isLoginScreen) {

            composeTestRule
                .onNodeWithText("Số điện thoại / Email")
                .performTextInput("thuy.tran@megamart.vn")

            composeTestRule
                .onNodeWithText("Mật khẩu")
                .performTextInput("123")

            composeTestRule
                .onNodeWithText("ĐĂNG NHẬP")
                .performClick()
        }

        // Bước 3: Chờ giao diện chính xuất hiện
        composeTestRule.waitUntil(timeoutMillis = 20000) {
            composeTestRule
                .onAllNodesWithText("Giao dịch")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Bước 4: Mở tab Giao dịch
        composeTestRule
            .onNodeWithText("Giao dịch")
            .performClick()

        // Bước 5: Chờ màn hình danh sách phiếu
        composeTestRule.waitUntil(timeoutMillis = 20000) {
            composeTestRule
                .onAllNodesWithText("DANH SÁCH PHIẾU GIAO DỊCH")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    // Lấy ViewModel phiếu nhập
    private fun getInboundViewModel(): CreateInboundReceiptViewModel {

        lateinit var viewModel: CreateInboundReceiptViewModel

        composeTestRule.runOnUiThread {
            viewModel =
                ViewModelProvider(composeTestRule.activity)
                    .get(CreateInboundReceiptViewModel::class.java)
        }

        return viewModel
    }

    // Lấy ViewModel phiếu xuất
    private fun getOutboundViewModel(): CreateOutboundReceiptViewModel {

        lateinit var viewModel: CreateOutboundReceiptViewModel

        composeTestRule.runOnUiThread {
            viewModel =
                ViewModelProvider(composeTestRule.activity)
                    .get(CreateOutboundReceiptViewModel::class.java)
        }

        return viewModel
    }

    // Chờ ViewModel nhận được kết quả quét từ API
    private fun waitForScanResult(
        scanStatus: StateFlow<ContinuousScanStatus>,
        isScanningBarcode: StateFlow<Boolean>
    ) {

        composeTestRule.waitUntil(timeoutMillis = 30000) {

            !isScanningBarcode.value &&
                    scanStatus.value !is ContinuousScanStatus.Idle
        }
    }

    // =========================================
    // AT_US302_001: QUÉT BARCODE HỢP LỆ - PHIẾU NHẬP
    // =========================================

    @Test
    fun AT_US302_001_inboundScanValidBarcode() {

        loginAndOpenTransactions()

        val viewModel = getInboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Gửi Barcode hợp lệ
        viewModel.addProductByBarcodeContinuous("8934561230002")

        // Bước 2: Chờ API trả kết quả
        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 3: Kiểm tra trạng thái quét thành công
        assertTrue(
            "Không nhận được trạng thái quét thành công",
            viewModel.scanStatus.value is ContinuousScanStatus.Success
        )

        // Bước 4: Kiểm tra sản phẩm được thêm vào danh sách
        assertEquals(
            "Danh sách phải có 1 sản phẩm",
            1,
            viewModel.selectedItems.value.size
        )

        assertEquals(
            "ID sản phẩm không chính xác",
            2,
            viewModel.selectedItems.value[0].productId
        )

        assertEquals(
            "Số lượng ban đầu phải bằng 1",
            1,
            viewModel.selectedItems.value[0].quantity
        )
    }

    // =========================================
    // AT_US302_002: BARCODE KHÔNG TỒN TẠI - PHIẾU NHẬP
    // =========================================

    @Test
    fun AT_US302_002_inboundScanInvalidBarcode() {

        loginAndOpenTransactions()

        val viewModel = getInboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Gửi Barcode không tồn tại
        viewModel.addProductByBarcodeContinuous("9902049999999")

        // Bước 2: Chờ API trả kết quả
        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 3: Kiểm tra trạng thái lỗi
        assertTrue(
            "Phải trả về trạng thái lỗi khi Barcode không tồn tại",
            viewModel.scanStatus.value is ContinuousScanStatus.Error
        )

        // Bước 4: Kiểm tra không thêm sản phẩm
        assertEquals(
            "Không được thêm sản phẩm khi Barcode không hợp lệ",
            0,
            viewModel.selectedItems.value.size
        )
    }

    // =========================================
    // AT_US302_003: QUÉT TRÙNG - PHIẾU NHẬP
    // =========================================

    @Test
    fun AT_US302_003_inboundScanDuplicateBarcode() {

        loginAndOpenTransactions()

        val viewModel = getInboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Quét sản phẩm lần thứ nhất
        viewModel.addProductByBarcodeContinuous("8934561230002")

        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 2: Đặt lại trạng thái quét
        viewModel.resetScanStatus()

        // Bước 3: Quét lại cùng Barcode
        viewModel.addProductByBarcodeContinuous("8934561230002")

        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 4: Kiểm tra không tạo dòng sản phẩm trùng
        assertEquals(
            "Không được tạo thêm dòng sản phẩm trùng",
            1,
            viewModel.selectedItems.value.size
        )

        // Bước 5: Kiểm tra số lượng không tự tăng
        assertEquals(
            "Số lượng phải giữ nguyên bằng 1",
            1,
            viewModel.selectedItems.value[0].quantity
        )

        // Bước 6: Kiểm tra thông báo quét trùng
        val status = viewModel.scanStatus.value

        assertTrue(
            "Phải thông báo sản phẩm đã có trong danh sách",
            status is ContinuousScanStatus.Success &&
                    status.message.contains("Đã có")
        )
    }

    // =========================================
    // AT_US302_004: QUÉT BARCODE HỢP LỆ - PHIẾU XUẤT
    // =========================================

    @Test
    fun AT_US302_004_outboundScanValidBarcode() {

        loginAndOpenTransactions()

        val viewModel = getOutboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Gửi Barcode hợp lệ
        viewModel.addProductByBarcodeContinuous("8934561230002")

        // Bước 2: Chờ API trả kết quả
        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 3: Kiểm tra quét thành công
        assertTrue(
            "Không nhận được trạng thái quét thành công",
            viewModel.scanStatus.value is ContinuousScanStatus.Success
        )

        // Bước 4: Kiểm tra sản phẩm được thêm vào giỏ
        assertEquals(
            "Giỏ hàng phải có 1 sản phẩm",
            1,
            viewModel.cartItems.value.size
        )

        assertEquals(
            "ID sản phẩm không chính xác",
            2,
            viewModel.cartItems.value[0].productId
        )

        assertEquals(
            "Số lượng xuất ban đầu phải bằng 1",
            1,
            viewModel.cartItems.value[0].exportQuantity
        )
    }

    // =========================================
    // AT_US302_005: BARCODE KHÔNG TỒN TẠI - PHIẾU XUẤT
    // =========================================

    @Test
    fun AT_US302_005_outboundScanInvalidBarcode() {

        loginAndOpenTransactions()

        val viewModel = getOutboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Gửi Barcode không tồn tại
        viewModel.addProductByBarcodeContinuous("9902049999999")

        // Bước 2: Chờ API trả kết quả
        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 3: Kiểm tra trạng thái lỗi
        assertTrue(
            "Phải trả về trạng thái lỗi khi Barcode không tồn tại",
            viewModel.scanStatus.value is ContinuousScanStatus.Error
        )

        // Bước 4: Kiểm tra giỏ hàng không có sản phẩm
        assertEquals(
            "Không được thêm sản phẩm không tồn tại",
            0,
            viewModel.cartItems.value.size
        )
    }

    // =========================================
    // AT_US302_006: QUÉT TRÙNG - PHIẾU XUẤT
    // =========================================

    @Test
    fun AT_US302_006_outboundScanDuplicateBarcode() {

        loginAndOpenTransactions()

        val viewModel = getOutboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Quét Barcode lần thứ nhất
        viewModel.addProductByBarcodeContinuous("8934561230002")

        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 2: Đặt lại trạng thái quét
        viewModel.resetScanStatus()

        // Bước 3: Quét lại cùng Barcode
        viewModel.addProductByBarcodeContinuous("8934561230002")

        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 4: Kiểm tra không tạo dòng sản phẩm trùng
        assertEquals(
            "Giỏ hàng không được có dòng sản phẩm trùng",
            1,
            viewModel.cartItems.value.size
        )

        // Bước 5: Kiểm tra số lượng không tự tăng
        assertEquals(
            "Số lượng xuất phải giữ nguyên bằng 1",
            1,
            viewModel.cartItems.value[0].exportQuantity
        )

        // Bước 6: Kiểm tra thông báo
        val status = viewModel.scanStatus.value

        assertTrue(
            "Phải thông báo sản phẩm đã có trong danh sách",
            status is ContinuousScanStatus.Success &&
                    status.message.contains("Đã có")
        )
    }

    // =========================================
    // AT_US302_007: QUÉT SẢN PHẨM HẾT HÀNG - PHIẾU XUẤT
    // =========================================

    @Test
    fun AT_US302_007_outboundScanOutOfStockProduct() {

        loginAndOpenTransactions()

        val viewModel = getOutboundViewModel()

        viewModel.resetForm()
        viewModel.resetScanStatus()

        // Bước 1: Quét sản phẩm Chupa Chups có tồn kho bằng 0
        viewModel.addProductByBarcodeContinuous("8934561230017")

        // Bước 2: Chờ API trả kết quả
        waitForScanResult(
            viewModel.scanStatus,
            viewModel.isScanningBarcode
        )

        // Bước 3: Kiểm tra trạng thái lỗi
        val status = viewModel.scanStatus.value

        assertTrue(
            "Phải từ chối sản phẩm đã hết hàng",
            status is ContinuousScanStatus.Error
        )

        // Bước 4: Kiểm tra không thêm vào giỏ hàng
        assertEquals(
            "Không được thêm sản phẩm hết hàng vào phiếu xuất",
            0,
            viewModel.cartItems.value.size
        )

        // Bước 5: Kiểm tra thông báo lỗi
        assertTrue(
            "Thông báo phải thể hiện sản phẩm đã hết tồn kho",
            status is ContinuousScanStatus.Error &&
                    status.message.contains("hết tồn kho")
        )
    }
}
