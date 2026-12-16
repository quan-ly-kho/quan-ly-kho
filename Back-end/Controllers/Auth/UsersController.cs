using System.Security.Claims;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.Auth;
using SupermarketAPI.DTOs.Product;

namespace SupermarketAPI.Controllers.Users
{
    [ApiController]
    [Route("api/v1/users")]
    [Authorize]
    public class UsersController : ControllerBase
    {
        private readonly MegaMartInventoryDbContext _context;

        public UsersController(MegaMartInventoryDbContext context)
        {
            _context = context;
        }

        // ST-4.03.2: Lưu/cập nhật FCM Token khi người dùng đăng nhập trên điện thoại
        [HttpPost("fcm-token")]
        public async Task<IActionResult> UpdateFcmToken([FromBody] UpdateFcmTokenRequest request)
        {
            var userIdClaim = User.FindFirst(ClaimTypes.NameIdentifier)?.Value
                           ?? User.FindFirst("userId")?.Value;

            if (!int.TryParse(userIdClaim, out int userId))
                return Unauthorized(ApiResponse<object>.ErrorResult("Không xác định được người dùng!", null, 401));

            var user = await _context.Users.FirstOrDefaultAsync(u => u.UserId == userId);
            if (user == null)
                return NotFound(ApiResponse<object>.ErrorResult("Không tìm thấy tài khoản!", null, 404));

            user.FcmToken = request.FcmToken.Trim();
            await _context.SaveChangesAsync();

            return Ok(ApiResponse<object?>.SuccessResult(null, "Cập nhật FCM Token thành công!", 200));
        }
    }
}