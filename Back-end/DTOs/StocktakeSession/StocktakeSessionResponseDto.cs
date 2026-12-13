namespace SupermarketAPI.DTOs.StocktakeSession
{
    public class StocktakeSessionResponseDto
    {
        public int SessionId { get; set; }
        public string Code { get; set; } = string.Empty;
        public string Name { get; set; } = string.Empty;
        public string Status { get; set; } = "Open";
        public int CreatedBy { get; set; }
        public string? CreatedByName { get; set; }
        public int? AssignedTo { get; set; }
        public string? AssignedToName { get; set; }
        public string? Note { get; set; }
        public DateTime CreatedAt { get; set; }
        public int TotalItems { get; set; }
        public DateTime? CompletedAt { get; set; }
    }
}
