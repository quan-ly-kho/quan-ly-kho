using System.Security.Claims;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Controllers.Users;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.Auth;
using SupermarketAPI.Models.Auth;
using Xunit;

namespace SupermarketAPI.Tests.Epic4.US403
{
    public class UsersFcmTokenTests
    {
        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .Options;

            return new MegaMartInventoryDbContext(options);
        }

        private static UsersController CreateControllerWithClaims(
            MegaMartInventoryDbContext context,
            params Claim[] claims)
        {
            var controller = new UsersController(context);
            var identity = new ClaimsIdentity(claims, "TestAuth");
            controller.ControllerContext = new ControllerContext
            {
                HttpContext = new DefaultHttpContext
                {
                    User = new ClaimsPrincipal(identity)
                }
            };
            return controller;
        }

        [Fact]
        public async Task UpdateFcmToken_ValidUserAndToken_SavesTrimmedTokenToDb()
        {
            using var context = CreateInMemoryContext();
            context.Users.Add(new User
            {
                UserId = 1,
                FullName = "Admin Test",
                Phone_Email = "admin@megamart.vn",
                PasswordHash = "hash",
                Role = "Admin",
                Status = true,
                FcmToken = null
            });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithClaims(
                context,
                new Claim(ClaimTypes.NameIdentifier, "1"));

            var request = new UpdateFcmTokenRequest
            {
                FcmToken = "  sample-fcm-token-123  "
            };

            var result = await controller.UpdateFcmToken(request);

            Assert.IsType<OkObjectResult>(result);
            var updatedUser = await context.Users.FirstAsync(u => u.UserId == 1);
            Assert.Equal("sample-fcm-token-123", updatedUser.FcmToken);
        }

        [Fact]
        public async Task UpdateFcmToken_UsesCustomUserIdClaim_UpdatesSuccessfully()
        {
            using var context = CreateInMemoryContext();
            context.Users.Add(new User
            {
                UserId = 5,
                FullName = "Manager Test",
                Phone_Email = "manager@megamart.vn",
                PasswordHash = "hash",
                Role = "Manager",
                Status = true
            });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithClaims(
                context,
                new Claim("userId", "5"));

            var result = await controller.UpdateFcmToken(new UpdateFcmTokenRequest
            {
                FcmToken = "token-from-custom-claim"
            });

            Assert.IsType<OkObjectResult>(result);
            var updatedUser = await context.Users.FirstAsync(u => u.UserId == 5);
            Assert.Equal("token-from-custom-claim", updatedUser.FcmToken);
        }

        [Fact]
        public async Task UpdateFcmToken_MissingUserIdClaim_ReturnsUnauthorized()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateControllerWithClaims(context);

            var result = await controller.UpdateFcmToken(new UpdateFcmTokenRequest
            {
                FcmToken = "some-token"
            });

            var unauthorized = Assert.IsType<UnauthorizedObjectResult>(result);
            Assert.Equal(401, unauthorized.StatusCode);
        }

        [Fact]
        public async Task UpdateFcmToken_UserNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateControllerWithClaims(
                context,
                new Claim(ClaimTypes.NameIdentifier, "999"));

            var result = await controller.UpdateFcmToken(new UpdateFcmTokenRequest
            {
                FcmToken = "some-token"
            });

            var notFound = Assert.IsType<NotFoundObjectResult>(result);
            Assert.Equal(404, notFound.StatusCode);
        }
    }
}