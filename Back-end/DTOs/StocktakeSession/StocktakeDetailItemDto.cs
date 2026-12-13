namespace SupermarketAPI.DTOs.StocktakeSession
{
    public class StocktakeSessionItemsResponseDto
    {
        public int SessionId { get; set; }
        public string Code { get; set; } = string.Empty;
        public string Name { get; set; } = string.Empty;
        public string Status { get; set; } = string.Empty;
        public int? AssignedTo { get; set; }
        public string? Note { get; set; }
        public DateTime CreatedAt { get; set; }
        public DateTime? CompletedAt { get; set; }
        public List<StocktakeDetailItemDto> Items { get; set; } = new();
    }

    public class StocktakeDetailItemDto
    {
        public int DetailId { get; set; }
        public int ProductId { get; set; }
        public string Sku { get; set; } = string.Empty;
        public string ProductName { get; set; } = string.Empty;
        public string Barcode { get; set; } = string.Empty;
        public string Unit { get; set; } = string.Empty;
        public int ExpectedQty { get; set; }      // SystemQuantity (Tồn lý thuyết)
        public int? ActualQty { get; set; }       // ActualQuantity (Null = chưa đếm)
        public int Difference { get; set; }       // Chênh lệch (Thực tế - Lý thuyết)
        public string? Note { get; set; }
    }
}