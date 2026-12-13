package appmobile.example.quan_ly_kho.data.model.stocktake

data class StocktakeSessionDetailsResponse(
    val sessionId: Int,
    val code: String,
    val name: String,
    val status: String, // "Open" | "Closed"
    val assignedTo: Int? = null,
    val note: String? = null,
    val createdAt: String,
    val completedAt: String? = null,
    val items: List<StocktakeDetailItem> = emptyList()
)

data class StocktakeDetailItem(
    val detailId: Int,
    val productId: Int,
    val sku: String,
    val productName: String,
    val barcode: String = "",
    val unit: String = "",
    val expectedQty: Int,
    val actualQty: Int? = null, // null = chưa đếm, >= 0 = đã nhập
    val difference: Int = 0,
    val note: String? = null
)

data class UpdateStocktakeQtyRequest(
    val items: List<StocktakeItemQtyInput>
)

data class StocktakeItemQtyInput(
    val productId: Int,
    val actualQty: Int,
    val note: String? = null
)

data class StocktakeActionResponse(
    val message: String? = null,
    val sessionId: Int? = null,
    val code: String? = null,
    val status: String? = null,
    val completedAt: String? = null
)