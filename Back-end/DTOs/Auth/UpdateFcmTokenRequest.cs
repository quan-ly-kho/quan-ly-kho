using System.ComponentModel.DataAnnotations;

namespace SupermarketAPI.DTOs.Auth
{
    public class UpdateFcmTokenRequest
    {
        [Required(ErrorMessage = "FcmToken không được để trống.")]
        public string FcmToken { get; set; } = string.Empty;
    }
}