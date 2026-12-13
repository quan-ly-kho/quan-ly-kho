package appmobile.example.quan_ly_kho.data.model.stocktake
data class NextCodeDto(
    val code: String
)
data class StocktakeSessionItem(
    val sessionId: Int,
    val code: String,
    val name: String,
    val status: String, // "Open" | "Closed"
    val createdBy: Int,
    val createdByName: String? = null,
    val assignedTo: Int? = null,
    val assignedToName: String? = null,
    val note: String? = null,
    val createdAt: String,
    val completedAt: String? = null,
    val totalItems: Int = 0
)