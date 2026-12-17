package appmobile.example.quan_ly_kho.data.remote

import appmobile.example.quan_ly_kho.data.model.AuthResponse
import appmobile.example.quan_ly_kho.data.model.LoginRequest
import appmobile.example.quan_ly_kho.data.model.UserInfoResponse
import appmobile.example.quan_ly_kho.data.model.category.CategoryResponse
import appmobile.example.quan_ly_kho.data.model.product.ApiResponse
import appmobile.example.quan_ly_kho.data.model.product.CheckBarcodeData
import appmobile.example.quan_ly_kho.data.model.product.ProductDetailResponse
import appmobile.example.quan_ly_kho.data.model.product.ProductListContainer
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.product.UpdateMinStockRequest
import appmobile.example.quan_ly_kho.data.model.receipt.CreateInventoryReceiptRequest
import appmobile.example.quan_ly_kho.data.model.receipt.InventoryReceiptResponse
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptDetailResponseDto
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptListItemDto
import appmobile.example.quan_ly_kho.data.model.receipt.RejectReceiptRequest
import appmobile.example.quan_ly_kho.data.model.statistics.ChartStatisticsResponse
import appmobile.example.quan_ly_kho.data.model.statistics.TopExportedResponse
import appmobile.example.quan_ly_kho.data.model.statistics.OldestStockResponse
import appmobile.example.quan_ly_kho.data.model.stocktake.CreateStocktakeRequest
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeActionResponse
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeSessionDetailsResponse
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeSessionItem
import appmobile.example.quan_ly_kho.data.model.stocktake.UpdateStocktakeQtyRequest
import appmobile.example.quan_ly_kho.data.model.stocktake.UserSummaryResponse
import appmobile.example.quan_ly_kho.data.model.supplier.SupplierResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

interface ApiService {

    // 1. API ĐĂNG NHẬP
    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<AuthResponse>

    // ST-1.02.3: API LẤY THÔNG TIN & VAI TRÒ NGƯỜI DÙNG HIỆN TẠI TỪ TOKEN
    @GET("api/v1/auth/me")
    suspend fun getCurrentUser(
        @Header("Authorization") token: String? = null
    ): Response<UserInfoResponse>


    // 2. API BIỂU ĐỒ NHẬP - XUẤT
    @GET("api/v1/statistics/chart")
    suspend fun getChartStatistics(
        @Header("Authorization") token: String,
        @Query("filter") filter: String,
        @Query("groupBy") groupBy: String
    ): Response<ChartStatisticsResponse>


    // 3. API TOP SẢN PHẨM XUẤT NHIỀU NHẤT
    @GET("api/v1/statistics/top-exported")
    suspend fun getTopExportedProducts(
        @Header("Authorization") token: String,
        @Query("filter") filter: String,
        @Query("top") top: Int
    ): Response<TopExportedResponse>


    // 4. API TOP SẢN PHẨM TỒN KHO LÂU NHẤT
    @GET("api/v1/statistics/oldest-stock")
    suspend fun getOldestStockProducts(
        @Header("Authorization") token: String,
        @Query("filter") filter: String,
        @Query("top") top: Int
    ): Response<OldestStockResponse>


    @GET("api/v1/categories")
    suspend fun getCategories(): Response<ApiResponse<List<CategoryResponse>>>


    @GET("api/v1/products")
    suspend fun getProducts(
        @Query("search") search: String? = null
    ): Response<ApiResponse<ProductListContainer>>


    @Multipart
    @POST("api/v1/products")
    suspend fun createProduct(
        @Part("ProductName") productName: RequestBody,
        @Part("CategoryId") categoryId: RequestBody,
        @Part("SKU") sku: RequestBody,
        @Part("SellingPrice") sellingPrice: RequestBody,
        @Part("StockQuantity") stockQuantity: RequestBody,
        @Part("MinStockLevel") minStockLevel: RequestBody,
        @Part("Barcode") barcode: RequestBody? = null,
        @Part("Unit") unit: RequestBody? = null,
        @Part("ImportPrice") importPrice: RequestBody? = null,
        @Part imageFile: MultipartBody.Part
    ): Response<ApiResponse<ProductResponse>>

    @GET("api/v1/products/check-barcode")
    suspend fun checkBarcode(
        @Query("barcode") barcode: String
    ): Response<ApiResponse<CheckBarcodeData>>

    // ST-3.01.3: Lấy danh sách nhà cung cấp
    @GET("api/v1/suppliers")
    suspend fun getSuppliers(
        @Query("search") search: String? = null
    ): Response<ApiResponse<List<SupplierResponse>>>

    // ST-3.01.4: Tạo phiếu nhập/xuất kho (PENDING)
    @POST("api/v1/inventory-receipts")
    suspend fun createInventoryReceipt(
        @Body request: CreateInventoryReceiptRequest
    ): Response<ApiResponse<InventoryReceiptResponse>>

    @GET("api/v1/inventory-receipts/next-code")
    suspend fun getNextReceiptCode(
        @Query("receiptType") receiptType: String
    ): Response<ApiResponse<String>>

    // ST-2.03.1: Cập nhật mức tồn kho tối thiểu (min_stock)
    @PUT("api/v1/products/{id}/min-stock")
    suspend fun updateMinStock(
        @Path("id") productId: Int,
        @Body request: UpdateMinStockRequest
    ): Response<ApiResponse<ProductResponse>>

    @GET("api/v1/products/by-barcode")
    suspend fun getProductByBarcode(
        @Query("code") code: String
    ): Response<ProductResponse>

    @GET("api/v1/products/{id}")
    suspend fun getProductById(@Path("id") id: Int): Response<ProductDetailResponse>


    @GET("api/v1/stocktake-sessions/next-code")
    suspend fun getNextStocktakeCode(): Response<StocktakeSessionItem>

    @GET("api/v1/stocktake-sessions")
    suspend fun getStocktakeSessions(
        @Query("status") status: String? = null,
        @Query("month") month: Int? = null,
        @Query("year") year: Int? = null
    ): Response<List<StocktakeSessionItem>>

    @POST("api/v1/stocktake-sessions")
    suspend fun createStocktakeSession(
        @Body request: CreateStocktakeRequest
    ): Response<StocktakeSessionItem>

    @GET("api/v1/stocktake-sessions/managers")
    suspend fun getUsers(): Response<ApiResponse<List<UserInfoResponse>>>

    // ST-4.02.1: Lấy danh sách chi tiết các mặt hàng cần đếm trong kỳ kiểm kho
    @GET("api/v1/inventory-checks/{id}/details")
    suspend fun getStocktakeSessionDetails(
        @Path("id") sessionId: Int
    ): Response<StocktakeSessionDetailsResponse>

    // ST-4.02.2: Lưu nháp số lượng đếm thực tế (actual_qty)
    @PUT("api/v1/inventory-checks/{id}/update-qty")
    suspend fun updateStocktakeActualQty(
        @Path("id") sessionId: Int,
        @Body request: UpdateStocktakeQtyRequest
    ): Response<StocktakeActionResponse>

    // ST-4.02.3: Chốt phiếu báo cáo kiểm kê lên hệ thống
    @POST("api/v1/inventory-checks/{id}/complete")
    suspend fun completeStocktakeSession(
        @Path("id") sessionId: Int
    ): Response<StocktakeActionResponse>


    // Duyệt phiếu nhập/xuất kho

    // Lấy danh sách phiếu nhập/xuất kho có bộ lọc (ST-3.04.1)
    @GET("api/v1/inventory-receipts")
    suspend fun getInventoryReceipts(
        @Query("receiptType") receiptType: String? = null,
        @Query("status") status: String? = null,
        @Query("createdBy") createdBy: Int? = null,
        @Query("search") search: String? = null
    ): Response<ApiResponse<List<ReceiptListItemDto>>>

    // Xem chi tiết phiếu duyệt (ST-3.04.6)
    @GET("api/v1/inventory-receipts/{id}")
    suspend fun getReceiptDetail(
        @Path("id") id: Long
    ): Response<ApiResponse<ReceiptDetailResponseDto>>

    // Đồng ý duyệt phiếu (ST-3.04.2)
    @PUT("api/v1/inventory-receipts/{id}/approve")
    suspend fun approveInventoryReceipt(
        @Path("id") id: Long
    ): Response<ApiResponse<Any>>

    // ST-4.03.5: Gửi FCM Token của thiết bị lên Backend
    @POST("api/v1/users/fcm-token")
    suspend fun updateFcmToken(
        @Body request: appmobile.example.quan_ly_kho.data.model.UpdateFcmTokenRequest
    ): Response<ApiResponse<Any>>

    // Từ chối phiếu (ST-3.04.3)
    @PUT("api/v1/inventory-receipts/{id}/reject")
    suspend fun rejectInventoryReceipt(
        @Path("id") id: Long,
        @Body request: RejectReceiptRequest
    ): Response<ApiResponse<Any>>
}

