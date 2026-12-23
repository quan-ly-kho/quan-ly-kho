using System.Security.Claims;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Diagnostics;
using Microsoft.Extensions.Logging;
using Moq;
using SupermarketAPI.Controllers.InventoryReceipts;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.Models;
using SupermarketAPI.Models.Auth;
using SupermarketAPI.Services;
using Xunit;

namespace SupermarketAPI.Tests.Epic4.US403
{
    public class LowStockNotificationTests
    {
        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .ConfigureWarnings(w => w.Ignore(InMemoryEventId.TransactionIgnoredWarning))
                .Options;

            return new MegaMartInventoryDbContext(options);
        }

        private static InventoryReceiptsController CreateController(
            MegaMartInventoryDbContext context,
            IFcmNotificationService? fcmService,
            int managerId = 1,
            string role = "Admin")
        {
            var mockCodeGen = new Mock<IReceiptCodeGeneratorService>();
            var controller = new InventoryReceiptsController(context, mockCodeGen.Object, fcmService);

            var claims = new[]
            {
                new Claim(ClaimTypes.NameIdentifier, managerId.ToString()),
                new Claim(ClaimTypes.Role, role)
            };
            controller.ControllerContext = new ControllerContext
            {
                HttpContext = new DefaultHttpContext
                {
                    User = new ClaimsPrincipal(new ClaimsIdentity(claims, "TestAuth"))
                }
            };

            return controller;
        }

        private static async Task<long> SeedOutboundReceiptAsync(
            MegaMartInventoryDbContext context,
            int stockQuantity,
            int minStockLevel,
            int exportQuantity,
            string receiptType = "OUTBOUND",
            string? adminFcmToken = "admin-token-01")
        {
            var admin = new User
            {
                UserId = 1,
                FullName = "Admin Test",
                Phone_Email = "admin@megamart.vn",
                PasswordHash = "hash",
                Role = "Admin",
                Status = true,
                FcmToken = adminFcmToken
            };

            var category = new Category { CategoryId = 1, CategoryName = "Đồ uống" };
            var product = new Product
            {
                ProductId = 10,
                Sku = "SP010",
                ProductName = "Sữa tươi 1L",
                CategoryId = 1,
                Unit = "Hộp",
                StockQuantity = stockQuantity,
                MinStockLevel = minStockLevel,
                ImportPrice = 20000,
                SellingPrice = 30000,
                Status = true
            };

            var receipt = new InventoryReceipt
            {
                Id = 100,
                ReceiptCode = "PX-20261223-01",
                ReceiptType = receiptType,
                Status = "PENDING",
                CreatedBy = admin.UserId,
                TotalItems = 1,
                TotalQuantity = exportQuantity,
                CreatedAt = DateTime.Now,
                UpdatedAt = DateTime.Now,
                ReceiptDetails = new List<ReceiptDetail>
                {
                    new()
                    {
                        Id = 1,
                        ReceiptId = 100,
                        ProductId = product.ProductId,
                        Sku = product.Sku,
                        ProductName = product.ProductName,
                        Quantity = exportQuantity,
                        UnitPrice = 30000,
                        AvailableStock = stockQuantity
                    }
                }
            };

            context.Users.Add(admin);
            context.Categories.Add(category);
            context.Products.Add(product);
            context.InventoryReceipts.Add(receipt);
            await context.SaveChangesAsync();

            return receipt.Id;
        }

        [Fact]
        public async Task ApproveReceipt_OutboundDropsStockAtOrBelowMin_CallsFcmServiceOnce()
        {
            using var context = CreateInMemoryContext();
            var receiptId = await SeedOutboundReceiptAsync(
                context,
                stockQuantity: 15,
                minStockLevel: 10,
                exportQuantity: 6, // còn 9 <= 10 -> cảnh báo
                adminFcmToken: "admin-token-01");

            var mockFcm = new Mock<IFcmNotificationService>();
            var controller = CreateController(context, mockFcm.Object);

            var result = await controller.ApproveReceipt(receiptId);

            Assert.IsType<OkObjectResult>(result);
            mockFcm.Verify(s => s.SendLowStockAlertAsync(
                It.Is<IEnumerable<string>>(tokens => tokens.Contains("admin-token-01")),
                10,
                "Sữa tươi 1L",
                "SP010",
                9,
                10), Times.Once);
        }

        [Fact]
        public async Task ApproveReceipt_OutboundStockRemainsAboveMin_DoesNotCallFcmService()
        {
            using var context = CreateInMemoryContext();
            var receiptId = await SeedOutboundReceiptAsync(
                context,
                stockQuantity: 50,
                minStockLevel: 10,
                exportQuantity: 10); // còn 40 > 10 -> không cảnh báo

            var mockFcm = new Mock<IFcmNotificationService>();
            var controller = CreateController(context, mockFcm.Object);

            var result = await controller.ApproveReceipt(receiptId);

            Assert.IsType<OkObjectResult>(result);
            mockFcm.Verify(s => s.SendLowStockAlertAsync(
                It.IsAny<IEnumerable<string>>(),
                It.IsAny<int>(),
                It.IsAny<string>(),
                It.IsAny<string>(),
                It.IsAny<int>(),
                It.IsAny<int>()), Times.Never);
        }

        [Fact]
        public async Task ApproveReceipt_InboundReceipt_DoesNotCallFcmService()
        {
            using var context = CreateInMemoryContext();
            var receiptId = await SeedOutboundReceiptAsync(
                context,
                stockQuantity: 5,
                minStockLevel: 10,
                exportQuantity: 2,
                receiptType: "INBOUND"); // Nhập kho -> không gửi cảnh báo cận tồn

            var mockFcm = new Mock<IFcmNotificationService>();
            var controller = CreateController(context, mockFcm.Object);

            var result = await controller.ApproveReceipt(receiptId);

            Assert.IsType<OkObjectResult>(result);
            mockFcm.Verify(s => s.SendLowStockAlertAsync(
                It.IsAny<IEnumerable<string>>(),
                It.IsAny<int>(),
                It.IsAny<string>(),
                It.IsAny<string>(),
                It.IsAny<int>(),
                It.IsAny<int>()), Times.Never);
        }

        [Theory]
        [InlineData(null)]
        [InlineData("")]
        public async Task ApproveReceipt_NoAdminFcmToken_ApprovesSuccessfullyWithoutCallingFcm(string? token)
        {
            using var context = CreateInMemoryContext();
            var receiptId = await SeedOutboundReceiptAsync(
                context,
                stockQuantity: 10,
                minStockLevel: 10,
                exportQuantity: 5,
                adminFcmToken: token);

            var mockFcm = new Mock<IFcmNotificationService>();
            var controller = CreateController(context, mockFcm.Object);

            var result = await controller.ApproveReceipt(receiptId);

            Assert.IsType<OkObjectResult>(result);
            mockFcm.Verify(s => s.SendLowStockAlertAsync(
                It.IsAny<IEnumerable<string>>(),
                It.IsAny<int>(),
                It.IsAny<string>(),
                It.IsAny<string>(),
                It.IsAny<int>(),
                It.IsAny<int>()), Times.Never);
        }

        [Fact]
        public async Task ApproveReceipt_WhenFcmServiceIsNull_StillApprovesReceipt()
        {
            using var context = CreateInMemoryContext();
            var receiptId = await SeedOutboundReceiptAsync(
                context,
                stockQuantity: 10,
                minStockLevel: 10,
                exportQuantity: 5);

            var controller = CreateController(context, fcmService: null);

            var result = await controller.ApproveReceipt(receiptId);

            Assert.IsType<OkObjectResult>(result);
            var receipt = await context.InventoryReceipts.FirstAsync(r => r.Id == receiptId);
            Assert.Equal("APPROVED", receipt.Status);
        }

        [Fact]
        public async Task FcmNotificationService_WithoutCredentialFile_DoesNotThrow()
        {
            var mockLogger = new Mock<ILogger<FcmNotificationService>>();
            var mockEnv = new Mock<IWebHostEnvironment>();
            mockEnv.Setup(e => e.ContentRootPath).Returns(Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString()));

            var service = new FcmNotificationService(mockLogger.Object, mockEnv.Object);

            var exception = await Record.ExceptionAsync(() =>
                service.SendLowStockAlertAsync(
                    new[] { "token-1", "", "   " },
                    productId: 10,
                    productName: "Sữa tươi 1L",
                    sku: "SP010",
                    currentQty: 5,
                    minStockLevel: 10));

            Assert.Null(exception);
        }
    }
}