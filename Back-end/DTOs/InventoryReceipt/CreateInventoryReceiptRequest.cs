using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;

namespace SupermarketAPI.DTOs.InventoryReceipt
{
    public class CreateInventoryReceiptRequest
    {
        [Required(ErrorMessage = "Loại phiếu là bắt buộc (INBOUND hoặc OUTBOUND)")]
        public string ReceiptType { get; set; } = string.Empty;

        public int? SupplierId { get; set; }

        [MaxLength(100, ErrorMessage = "Vị trí nhận tối đa 100 ký tự")]
        public string? DestinationLocation { get; set; }

        public string? Note { get; set; }

        [Required(ErrorMessage = "Danh sách chi tiết phiếu là bắt buộc")]
        [MinLength(1, ErrorMessage = "Phiếu kho phải có ít nhất 1 sản phẩm")]
        public List<CreateReceiptDetailRequest> Details { get; set; } = new();
    }

    public class CreateReceiptDetailRequest
    {
        public int ProductId { get; set; }

        [MaxLength(50)]
        public string? Sku { get; set; }

        [Range(1, int.MaxValue, ErrorMessage = "Số lượng phải lớn hơn 0")]
        public int Quantity { get; set; }

        [Range(0.01, double.MaxValue, ErrorMessage = "Đơn giá phải lớn hơn 0")]
        public decimal? UnitPrice { get; set; }

        public DateOnly? ExpiryDate { get; set; }
    }
}
