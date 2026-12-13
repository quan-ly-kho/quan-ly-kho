namespace SupermarketAPI.DTOs.StocktakeSession
{
    public class UpdateStocktakeQtyRequest
    {
        public List<StocktakeItemQtyInput> Items { get; set; } = new();
    }

    public class StocktakeItemQtyInput
    {
        public int ProductId { get; set; }
        public int ActualQty { get; set; }
        public string? Note { get; set; }
    }
}