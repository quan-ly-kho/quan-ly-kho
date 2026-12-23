package appmobile.example.quan_ly_kho

import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.remote.ApiService
import appmobile.example.quan_ly_kho.ui.features.product.ContinuousScanStatus
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CreateOutboundReceiptViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockApiService: ApiService
    private lateinit var viewModel: CreateOutboundReceiptViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockApiService = mock(ApiService::class.java)
        viewModel = CreateOutboundReceiptViewModel(apiService = mockApiService)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `quet ma vach hop le chua co trong gio se them moi voi so luong 1`() = runTest {
        // TODO: Thay ProductDto bằng tên class model mà getProductByBarcode trả về
        val fakeProduct = ProductResponse(
            id = 1,
            name = "Sữa tươi Vinamilk",
            sku = "SUA-001",
            unit = "Hộp",
            stock = 10,
            price = 32000.0,
            categoryId = 3
        )
        `when`(mockApiService.getProductByBarcode("8934563138165"))
            .thenReturn(Response.success(fakeProduct))

        viewModel.addProductByBarcodeContinuous("8934563138165")
        advanceUntilIdle()

        val cart = viewModel.cartItems.value
        assertEquals(1, cart.size)
        assertEquals(1, cart[0].productId)
        assertEquals(1, cart[0].exportQuantity)

        val status = viewModel.scanStatus.value
        assertTrue(status is ContinuousScanStatus.Success)
        assertTrue((status as ContinuousScanStatus.Success).message.contains("Đã thêm"))
        assertFalse(viewModel.isScanningBarcode.value)
    }

    @Test
    fun `quet ma vach da co trong gio se khong cong don so luong`() = runTest {
        val fakeProduct = ProductResponse(
            id = 1,
            name = "Sữa tươi Vinamilk",
            sku = "SUA-001",
            unit = "Hộp",
            stock = 10,
            price = 32000.0,
            categoryId = 2
        )
        `when`(mockApiService.getProductByBarcode("8934563138165"))
            .thenReturn(Response.success(fakeProduct))

        // Quét lần 1
        viewModel.addProductByBarcodeContinuous("8934563138165")
        advanceUntilIdle()

        // Quét lần 2 cùng mã
        viewModel.addProductByBarcodeContinuous("8934563138165")
        advanceUntilIdle()

        val cart = viewModel.cartItems.value
        assertEquals(1, cart.size)
        assertEquals(1, cart[0].exportQuantity) // Vẫn là 1, không cộng dồn

        val status = viewModel.scanStatus.value
        assertTrue(status is ContinuousScanStatus.Success)
        assertTrue((status as ContinuousScanStatus.Success).message.contains("Đã có"))
    }

    @Test
    fun `quet ma vach san pham het ton kho se bao loi va khong them vao gio`() = runTest {
        val outOfStockProduct = ProductResponse(
            id = 2,
            name = "Mì Hảo Hảo",
            sku = "MI-001",
            unit = "Gói",
            stock = 0,
            price = 5000.0,
            categoryId = 1
        )
        `when`(mockApiService.getProductByBarcode("8934563111111"))
            .thenReturn(Response.success(outOfStockProduct))

        viewModel.addProductByBarcodeContinuous("8934563111111")
        advanceUntilIdle()

        assertTrue(viewModel.cartItems.value.isEmpty())
        val status = viewModel.scanStatus.value
        assertTrue(status is ContinuousScanStatus.Error)
        assertTrue((status as ContinuousScanStatus.Error).message.contains("hết tồn kho"))
    }

    @Test
    fun `quet ma vach khong ton tai tra ve 404 se bao loi`() = runTest {
        val errorBody = """{"message":"Not found"}""".toResponseBody("application/json".toMediaType())
        `when`(mockApiService.getProductByBarcode("0000000000000"))
            .thenReturn(Response.error(404, errorBody))

        viewModel.addProductByBarcodeContinuous("0000000000000")
        advanceUntilIdle()

        assertTrue(viewModel.cartItems.value.isEmpty())
        val status = viewModel.scanStatus.value
        assertTrue(status is ContinuousScanStatus.Error)
        assertTrue((status as ContinuousScanStatus.Error).message.contains("không tồn tại"))
    }

    @Test
    fun `quet ma vach khi loi mang se bat exception va bao loi`() = runTest {
        `when`(mockApiService.getProductByBarcode("8934563138165"))
            .thenThrow(RuntimeException("Timeout"))

        viewModel.addProductByBarcodeContinuous("8934563138165")
        advanceUntilIdle()

        assertTrue(viewModel.cartItems.value.isEmpty())
        val status = viewModel.scanStatus.value
        assertTrue(status is ContinuousScanStatus.Error)
        assertTrue((status as ContinuousScanStatus.Error).message.contains("Lỗi tra cứu"))
        assertFalse(viewModel.isScanningBarcode.value)
    }

    @Test
    fun `quet ma rong hoac chi co khoang trang se bi bo qua`() = runTest {
        viewModel.addProductByBarcodeContinuous("   ")
        advanceUntilIdle()

        assertTrue(viewModel.cartItems.value.isEmpty())
        assertEquals(ContinuousScanStatus.Idle, viewModel.scanStatus.value)
        assertFalse(viewModel.isScanningBarcode.value)
    }
}