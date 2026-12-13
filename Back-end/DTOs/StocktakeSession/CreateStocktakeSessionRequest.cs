namespace SupermarketAPI.DTOs.StocktakeSession
{
    public class CreateStocktakeSessionRequest
    {
        public string? Name { get; set; }
        public int? AssignedTo { get; set; }
        public int? CategoryId { get; set; } // null = Toàn bộ kho
        public string? Note { get; set; }
    }
}
