using System;
using System.Collections.Generic;
using System.Linq;
using System.Reflection;
using System.Security.Claims;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Diagnostics;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.StocktakeSession;
using SupermarketAPI.Models;
using SupermarketAPI.Models.Auth;
using Xunit;

namespace SupermarketAPI.Tests.Epic4
{
    public class StocktakeSessionsControllerTests
    {
        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                // Bỏ qua cảnh báo Transaction vì InMemory DB không hỗ trợ transaction thật
                .ConfigureWarnings(w => w.Ignore(InMemoryEventId.TransactionIgnoredWarning))
                .Options;

            return new MegaMartInventoryDbContext(options);
        }

        private static StocktakeSessionsController CreateControllerWithUser(
            MegaMartInventoryDbContext context,
            int? userId = 1,
            string role = "Admin")
        {
            var controller = new StocktakeSessionsController(context);

            var claims = new List<Claim> { new Claim(ClaimTypes.Role, role) };
            if (userId.HasValue)
            {
                claims.Add(new Claim(ClaimTypes.NameIdentifier, userId.Value.ToString()));
            }

            var identity = new ClaimsIdentity(claims, "TestAuth");
            var principal = new ClaimsPrincipal(identity);

            controller.ControllerContext = new ControllerContext
            {
                HttpContext = new DefaultHttpContext { User = principal }
            };

            return controller;
        }

        // ---------------------------------------------------------
        // ST-4.01.4: Auth - Chỉ Admin mới có quyền tạo kỳ kiểm kho
        // ---------------------------------------------------------
        [Fact]
        public void Create_HasAuthorizeAdminRoleAttribute()
        {
            var methodInfo = typeof(StocktakeSessionsController)
                .GetMethod(nameof(StocktakeSessionsController.Create));

            Assert.NotNull(methodInfo);

            var authorizeAttr = methodInfo!.GetCustomAttribute<AuthorizeAttribute>();
            Assert.NotNull(authorizeAttr);
            Assert.Equal("Admin", authorizeAttr!.Roles);
        }

        [Fact]
        public async Task Create_WhenUserIdClaimMissing_ReturnsUnauthorized()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateControllerWithUser(context, userId: null, role: "Admin");

            var request = new CreateStocktakeSessionRequest
            {
                Name = "Kiểm kho tháng 12"
            };

            var result = await controller.Create(request);

            var unauthorized = Assert.IsType<UnauthorizedObjectResult>(result);
            Assert.Equal(401, unauthorized.StatusCode);
        }

        // ---------------------------------------------------------
        // Validation: Thủ kho phụ trách không tồn tại / Không có sản phẩm
        // ---------------------------------------------------------
        [Fact]
        public async Task Create_WhenAssignedStaffNotFound_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateControllerWithUser(context, userId: 1, role: "Admin");

            var request = new CreateStocktakeSessionRequest
            {
                Name = "Kiểm kho cuối năm",
                AssignedTo = 999 // không tồn tại trong DB
            };

            var result = await controller.Create(request);

            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            Assert.Equal(400, badRequest.StatusCode);
            Assert.Empty(context.StocktakeSessions);
        }

        [Fact]
        public async Task Create_WhenNoProductsInScope_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 1, role: "Admin");

            var request = new CreateStocktakeSessionRequest
            {
                Name = "Kiểm kho danh mục rỗng",
                CategoryId = 1
            };

            var result = await controller.Create(request);

            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            Assert.Equal(400, badRequest.StatusCode);
            Assert.Empty(context.StocktakeSessions);
        }

        // ---------------------------------------------------------
        // ST-4.01.1 & ST-4.01.2: Tạo kỳ kiểm kho & Snapshot tồn kho
        // ---------------------------------------------------------
        [Fact]
        public async Task Create_WithValidCategoryScope_CreatesSessionAndSnapshotsOnlyMatchingProducts()
        {
            using var context = CreateInMemoryContext();
            context.Categories.AddRange(
                new Category { CategoryId = 1, CategoryName = "Đồ uống" },
                new Category { CategoryId = 2, CategoryName = "Bánh kẹo" }
            );
            context.Products.AddRange(
                new Product
                {
                    ProductId = 1,
                    ProductName = "Sữa tươi Vinamilk",
                    Sku = "SUA-01",
                    CategoryId = 1,
                    Unit = "Hộp",
                    StockQuantity = 50,
                    Status = true
                },
                new Product
                {
                    ProductId = 2,
                    ProductName = "Bánh Oreo",
                    Sku = "BANH-01",
                    CategoryId = 2,
                    Unit = "Gói",
                    StockQuantity = 80,
                    Status = true
                }
            );
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");
            var request = new CreateStocktakeSessionRequest
            {
                Name = "Kiểm kho Đồ uống T12",
                CategoryId = 1,
                Note = "Kiểm định kỳ"
            };

            // Act
            var result = await controller.Create(request);

            // Assert HTTP 201 CreatedAtAction
            var createdResult = Assert.IsType<CreatedAtActionResult>(result);
            Assert.Equal(201, createdResult.StatusCode);

            var dto = Assert.IsType<StocktakeSessionResponseDto>(createdResult.Value);
            Assert.Equal("Kiểm kho Đồ uống T12", dto.Name);
            Assert.Equal("Open", dto.Status);
            Assert.Equal(10, dto.CreatedBy);
            Assert.Equal(1, dto.TotalItems);

            // Assert DB snapshot
            var details = await context.StocktakeDetails
                .Where(d => d.SessionId == dto.SessionId)
                .ToListAsync();

            Assert.Single(details);
            Assert.Equal(1, details[0].ProductId);
            Assert.Equal(50, details[0].SystemQuantity);
            Assert.Null(details[0].ActualQuantity);
        }

        [Fact]
        public async Task Create_SnapshotSystemQuantity_RemainsUnchangedWhenStockChangesLater()
        {
            using var context = CreateInMemoryContext();
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            var product = new Product
            {
                ProductId = 1,
                ProductName = "Nước suối Aquafina",
                Sku = "NS-01",
                CategoryId = 1,
                Unit = "Chai",
                StockQuantity = 30,
                Status = true
            };
            context.Products.Add(product);
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");

            // Act: chốt snapshot (SystemQuantity = 30)
            await controller.Create(new CreateStocktakeSessionRequest { Name = "Snapshot test" });

            // Tồn kho thay đổi sau khi tạo kỳ kiểm kho
            product.StockQuantity = 12;
            await context.SaveChangesAsync();

            // Assert: giá trị đã snapshot trong StocktakeDetails vẫn là 30
            var detail = await context.StocktakeDetails.FirstAsync();
            Assert.Equal(30, detail.SystemQuantity);
        }

        // ---------------------------------------------------------
        // Các case bổ sung cho hàm Create (Edge Cases & Business Logic)
        // ---------------------------------------------------------
        [Fact]
        public async Task Create_WithoutCategoryId_SnapshotsAllProductsAcrossCategories()
        {
            using var context = CreateInMemoryContext();
            context.Categories.AddRange(
                new Category { CategoryId = 1, CategoryName = "Đồ uống" },
                new Category { CategoryId = 2, CategoryName = "Bánh kẹo" }
            );
            context.Products.AddRange(
                new Product { ProductId = 1, ProductName = "Sữa tươi", Sku = "SUA-01", CategoryId = 1, Unit = "Hộp", StockQuantity = 50, Status = true },
                new Product { ProductId = 2, ProductName = "Bánh Oreo", Sku = "BANH-01", CategoryId = 2, Unit = "Gói", StockQuantity = 80, Status = true }
            );
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");
            var request = new CreateStocktakeSessionRequest
            {
                Name = "Tổng kiểm kho toàn bộ",
                CategoryId = null // Không chọn danh mục -> lấy tất cả
            };

            var result = await controller.Create(request);

            var createdResult = Assert.IsType<CreatedAtActionResult>(result);
            var dto = Assert.IsType<StocktakeSessionResponseDto>(createdResult.Value);
            Assert.Equal(2, dto.TotalItems);

            var details = await context.StocktakeDetails
                .Where(d => d.SessionId == dto.SessionId)
                .ToListAsync();
            Assert.Equal(2, details.Count);
        }

        [Fact]
        public async Task Create_WhenNameIsBlank_GeneratesDefaultNameWithCode()
        {
            using var context = CreateInMemoryContext();
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            context.Products.Add(new Product { ProductId = 1, ProductName = "Nước suối", Sku = "NS-01", CategoryId = 1, Unit = "Chai", StockQuantity = 20, Status = true });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");
            var request = new CreateStocktakeSessionRequest
            {
                Name = "   " // Rỗng / toàn khoảng trắng
            };

            var result = await controller.Create(request);

            var createdResult = Assert.IsType<CreatedAtActionResult>(result);
            var dto = Assert.IsType<StocktakeSessionResponseDto>(createdResult.Value);
            Assert.False(string.IsNullOrWhiteSpace(dto.Code));
            Assert.Equal($"Kỳ kiểm kho {dto.Code}", dto.Name);
        }

        [Fact]
        public async Task Create_WithValidAssignedStaff_SavesAssignedToCorrectly()
        {
            using var context = CreateInMemoryContext();
            context.Users.Add(new User
            {
                UserId = 5,
                FullName = "Nguyễn Văn A",
                Phone_Email = "thukho1@example.com",
                PasswordHash = "hashed",
                Role = "Staff"
            });
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            context.Products.Add(new Product { ProductId = 1, ProductName = "Trà xanh", Sku = "TX-01", CategoryId = 1, Unit = "Chai", StockQuantity = 40, Status = true });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");
            var request = new CreateStocktakeSessionRequest
            {
                Name = "Giao việc kiểm kho",
                AssignedTo = 5
            };

            var result = await controller.Create(request);

            var createdResult = Assert.IsType<CreatedAtActionResult>(result);
            var dto = Assert.IsType<StocktakeSessionResponseDto>(createdResult.Value);
            Assert.Equal(5, dto.AssignedTo);

            var savedSession = await context.StocktakeSessions.FindAsync(dto.SessionId);
            Assert.NotNull(savedSession);
            Assert.Equal(5, savedSession!.AssignedTo);
        }

        [Fact]
        public async Task Create_WhenUserIdComesFromCustomClaim_UsesUserIdClaim()
        {
            using var context = CreateInMemoryContext();
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            context.Products.Add(new Product { ProductId = 1, ProductName = "Coca", Sku = "CC-01", CategoryId = 1, Unit = "Lon", StockQuantity = 10, Status = true });
            await context.SaveChangesAsync();

            var controller = new StocktakeSessionsController(context);
            var claims = new[]
            {
                new Claim("userId", "42"),
                new Claim(ClaimTypes.Role, "Admin")
            };
            controller.ControllerContext = new ControllerContext
            {
                HttpContext = new DefaultHttpContext
                {
                    User = new ClaimsPrincipal(new ClaimsIdentity(claims, "TestAuth"))
                }
            };

            var result = await controller.Create(new CreateStocktakeSessionRequest { Name = "Test claim userId" });

            var createdResult = Assert.IsType<CreatedAtActionResult>(result);
            var dto = Assert.IsType<StocktakeSessionResponseDto>(createdResult.Value);
            Assert.Equal(42, dto.CreatedBy);
        }

        [Fact]
        public async Task Create_CalledTwice_GeneratesDistinctSequentialCodes()
        {
            using var context = CreateInMemoryContext();
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            context.Products.Add(new Product { ProductId = 1, ProductName = "Pepsi", Sku = "PP-01", CategoryId = 1, Unit = "Lon", StockQuantity = 15, Status = true });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");

            var res1 = await controller.Create(new CreateStocktakeSessionRequest { Name = "Kỳ 1" });
            var res2 = await controller.Create(new CreateStocktakeSessionRequest { Name = "Kỳ 2" });

            var dto1 = Assert.IsType<StocktakeSessionResponseDto>(Assert.IsType<CreatedAtActionResult>(res1).Value);
            var dto2 = Assert.IsType<StocktakeSessionResponseDto>(Assert.IsType<CreatedAtActionResult>(res2).Value);

            Assert.NotEqual(dto1.Code, dto2.Code);
        }

        [Fact]
        public async Task Create_TrimsWhitespaceInNameAndNote()
        {
            using var context = CreateInMemoryContext();
            context.Categories.Add(new Category { CategoryId = 1, CategoryName = "Đồ uống" });
            context.Products.Add(new Product { ProductId = 1, ProductName = "Sting", Sku = "ST-01", CategoryId = 1, Unit = "Chai", StockQuantity = 25, Status = true });
            await context.SaveChangesAsync();

            var controller = CreateControllerWithUser(context, userId: 10, role: "Admin");
            var request = new CreateStocktakeSessionRequest
            {
                Name = "   Kiểm kho cuối năm   ",
                Note = "   Ghi chú cần trim   "
            };

            var result = await controller.Create(request);

            var createdResult = Assert.IsType<CreatedAtActionResult>(result);
            var dto = Assert.IsType<StocktakeSessionResponseDto>(createdResult.Value);
            Assert.Equal("Kiểm kho cuối năm", dto.Name);
            Assert.Equal("Ghi chú cần trim", dto.Note);
        }
    }
}