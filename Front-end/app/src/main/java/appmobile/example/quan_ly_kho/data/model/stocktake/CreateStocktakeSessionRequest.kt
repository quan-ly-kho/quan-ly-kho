package appmobile.example.quan_ly_kho.data.model.stocktake

data class CreateStocktakeRequest(
    val name: String? = null,
    val assignedTo: Int? = null,
    val categoryId: Int? = null, // null = Toàn bộ kho
    val note: String? = null
)
data class UserSummaryResponse(
    val id: Int,
    val fullName: String,
    val role: String
)