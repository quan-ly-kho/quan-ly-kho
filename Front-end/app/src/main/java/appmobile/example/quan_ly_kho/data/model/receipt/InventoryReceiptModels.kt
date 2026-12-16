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
    @SerializedName("totalItems") val totalItems: Int = 0,
    @SerializedName("totalQuantity") val totalQuantity: Int = 0,
    @SerializedName("createdByName") val createdByName: String? = null
)