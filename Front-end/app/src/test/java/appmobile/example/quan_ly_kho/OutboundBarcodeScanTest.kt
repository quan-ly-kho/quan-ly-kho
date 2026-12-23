package appmobile.example.quan_ly_kho

import appmobile.example.quan_ly_kho.ui.features.product.ContinuousScanStatus
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptViewModel
import appmobile.example.quan_ly_kho.ui.features.receipt.OutboundReceiptUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OutboundBarcodeScanTes {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: CreateOutboundReceiptViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        viewModel = CreateOutboundReceiptViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `addOrIncrementProduct them moi san pham hop le voi so luong 1`() {
        viewModel.addOrIncrementProduct(
            productId = 1,
            productName = "Sữa tươi Vinamilk",
            sku = "SUA-001",
            unit = "Hộp",
            availableStock = 10
        )

        val cart = viewModel.cartItems.value
        assertEquals(1, cart.size)
        assertEquals(1, cart[0].productId)
        assertEquals(1, cart[0].exportQuantity)
        assertFalse(cart[0].isOverStock)
        assertTrue(viewModel.scanFeedback.value?.contains("Đã thêm") == true)
    }

    @Test
    fun `addOrIncrementProduct tu choi san pham het ton kho`() {
        viewModel.addOrIncrementProduct(
            productId = 2,
            productName = "Mì Hảo Hảo",
            sku = "MI-001",
            unit = "Gói",
            availableStock = 0
        )

        assertTrue(viewModel.cartItems.value.isEmpty())
        assertTrue(viewModel.scanFeedback.value?.contains("hết hàng") == true)
    }

    @Test
    fun `addOrIncrementProduct quet trung tang so luong va canh bao neu vuot ton kho`() {
        viewModel.addOrIncrementProduct(1, "Nước suối", "NS-01", "Chai", availableStock = 1)
        viewModel.addOrIncrementProduct(1, "Nước suối", "NS-01", "Chai", availableStock = 1)

        val cart = viewModel.cartItems.value
        assertEquals(1, cart.size)
        assertEquals(2, cart[0].exportQuantity)
        assertTrue(cart[0].isOverStock)
        assertTrue(viewModel.scanFeedback.value?.contains("Vượt tồn kho") == true)
    }

    @Test
    fun `addProductByBarcodeContinuous bo qua ma rong hoac khoang trang`() = runTest {
        viewModel.addProductByBarcodeContinuous("   ")
        advanceUntilIdle()

        assertTrue(viewModel.cartItems.value.isEmpty())
        assertEquals(ContinuousScanStatus.Idle, viewModel.scanStatus.value)
        assertFalse(viewModel.isScanningBarcode.value)
    }

    @Test
    fun `updateItemQuantity va removeItem cap nhat gio hang dung`() {
        viewModel.addOrIncrementProduct(1, "Bánh Oreo", "BN-01", "Gói", availableStock = 10)
        viewModel.updateItemQuantity(productId = 1, newQuantity = 5)
        assertEquals(5, viewModel.cartItems.value[0].exportQuantity)

        // Số âm sẽ được ép về 0
        viewModel.updateItemQuantity(productId = 1, newQuantity = -3)
        assertEquals(0, viewModel.cartItems.value[0].exportQuantity)
        assertTrue(viewModel.cartItems.value[0].isInvalidQty)

        viewModel.removeItem(productId = 1)
        assertTrue(viewModel.cartItems.value.isEmpty())
    }

    @Test
    fun `submitOutboundReceipt bao loi khi gio hang rong`() {
        viewModel.submitOutboundReceipt()

        val state = viewModel.uiState.value
        assertTrue(state is OutboundReceiptUiState.Error)
        assertTrue((state as OutboundReceiptUiState.Error).message.contains("ít nhất 1 sản phẩm"))
    }

    @Test
    fun `submitOutboundReceipt bao loi khi co san pham vuot ton kho`() {
        viewModel.addOrIncrementProduct(1, "Đường cát", "DG-01", "Kg", availableStock = 2)
        viewModel.updateItemQuantity(1, 5)

        viewModel.submitOutboundReceipt()

        val state = viewModel.uiState.value
        assertTrue(state is OutboundReceiptUiState.Error)
        assertTrue((state as OutboundReceiptUiState.Error).message.contains("vượt tồn kho"))
    }

    @Test
    fun `resetForm xoa sach gio hang note search va feedback`() {
        viewModel.addOrIncrementProduct(1, "Sữa tươi", "SUA-001", "Hộp", availableStock = 10)
        viewModel.updateNote("Xuất gấp")
        viewModel.updateManualSearchQuery("Sữa")
        viewModel.selectArea(viewModel.shelfAreas.last())

        viewModel.resetForm()

        assertTrue(viewModel.cartItems.value.isEmpty())
        assertEquals("", viewModel.note.value)
        assertEquals("", viewModel.manualSearchQuery.value)
        assertEquals(viewModel.shelfAreas.first(), viewModel.selectedArea.value)
        assertNull(viewModel.scanFeedback.value)
        assertEquals(OutboundReceiptUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `resetScanStatus dua trang thai quet ve Idle`() {
        viewModel.resetScanStatus()
        assertEquals(ContinuousScanStatus.Idle, viewModel.scanStatus.value)
    }
}