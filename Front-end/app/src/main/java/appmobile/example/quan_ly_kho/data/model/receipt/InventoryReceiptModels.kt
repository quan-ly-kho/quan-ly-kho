package appmobile.example.quan_ly_kho.data.model.receipt

import com.google.gson.annotations.SerializedName

data class CreateInventoryReceiptRequest(
    @SerializedName("receiptType") val receiptType: String = "INBOUND",
    @SerializedName("supplierId") val supplierId: Int? = null,
    @SerializedName("destinationLocation") val destinationLocation: String? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("details") val details: List<CreateReceiptDetailRequest>
)

data class CreateReceiptDetailRequest(
    @SerializedName("productId") val productId: Int,
    @SerializedName("sku") val sku: String? = null,
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("unitPrice") val unitPrice: Double? = null,
    @SerializedName("expiryDate") val expiryDate: String? = null
)

data class InventoryReceiptResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("receiptCode") val receiptCode: String,
    @SerializedName("receiptType") val receiptType: String,
    @SerializedName("status") val status: String,
    @SerializedName("supplierId") val supplierId: Int? = null,
    @SerializedName("supplierName") val supplierName: String? = null,
    @SerializedName("destinationLocation") val destinationLocation: String? = null,
    @SerializedName("createdBy") val createdBy: Int,
    @SerializedName("note") val note: String? = null,
    @SerializedName("totalItems") val totalItems: Int,
    @SerializedName("totalQuantity") val totalQuantity: Int,
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("updatedAt") val updatedAt: String? = null,
    @SerializedName("details") val details: List<ReceiptDetailResponse> = emptyList()
)

data class ReceiptDetailResponse(
    @SerializedName("id") val id: Long,
    @SerializedName("productId") val productId: Int,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("unitPrice") val unitPrice: Double? = null,
    @SerializedName("expiryDate") val expiryDate: String? = null,
    @SerializedName("availableStock") val availableStock: Int? = null
)

data class ReceiptListItemDto(
    @SerializedName("id") val id: Long,
    @SerializedName("receiptCode") val receiptCode: String,
    @SerializedName("receiptType") val receiptType: String,
    @SerializedName("status") val status: String,
    @SerializedName("destinationLocation") val destinationLocation: String? = null,
    @SerializedName("supplierName") val supplierName: String? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("rejectionReason") val rejectionReason: String? = null,
    @SerializedName("totalItems") val totalItems: Int = 0,
    @SerializedName("totalQuantity") val totalQuantity: Int = 0,
    @SerializedName("createdBy") val createdBy: Int? = null,
    @SerializedName("createdByName") val createdByName: String? = null,
    @SerializedName("createdAt") val createdAt: String? = null
)

// Model hiển thị Màn hình Chi tiết phiếu duyệt (ST-3.04.6)
data class ReceiptDetailResponseDto(
    @SerializedName("id") val id: Long,
    @SerializedName("receiptCode") val receiptCode: String,
    @SerializedName("receiptType") val receiptType: String,
    @SerializedName("status") val status: String,
    @SerializedName("destinationLocation") val destinationLocation: String? = null,
    @SerializedName("supplierName") val supplierName: String? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("rejectionReason") val rejectionReason: String? = null,
    @SerializedName("totalItems") val totalItems: Int = 0,
    @SerializedName("totalQuantity") val totalQuantity: Int = 0,
    @SerializedName("createdByName") val createdByName: String? = null,
    @SerializedName("approvedByName") val approvedByName: String? = null,
    @SerializedName("approvedAt") val approvedAt: String? = null,
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("details") val details: List<ReceiptItemDetailDto> = emptyList()
)

data class ReceiptItemDetailDto(
    @SerializedName("id") val id: Long,
    @SerializedName("productId") val productId: Int,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("unit") val unit: String? = "Cái",
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("unitPrice") val unitPrice: Double = 0.0,
    @SerializedName("expiryDate") val expiryDate: String? = null,
    @SerializedName("availableStock") val availableStock: Int = 0
)

// Body gửi lên API PUT /api/v1/receipts/{id}/reject (ST-3.04.3 & ST-3.04.7)
data class RejectReceiptRequest(
    @SerializedName("rejectionReason") val rejectionReason: String
)
data class ReceiptSampleItem(
    val dbId: Long = 0L,
    val id: String,
    val type: String,
    val description: String,
    val quantity: Int,
    val totalItems: Int = 0,
    val partnerOrLocation: String = "",
    val createdBy: String,
    var status: String
)