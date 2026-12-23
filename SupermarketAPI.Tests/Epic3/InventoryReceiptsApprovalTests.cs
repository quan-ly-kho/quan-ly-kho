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
using Moq;
using SupermarketAPI.Controllers.InventoryReceipts;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.InventoryReceipt;
using SupermarketAPI.Models;
using SupermarketAPI.Models.Auth;
using SupermarketAPI.Services;
using Xunit;
using static SupermarketAPI.Controllers.InventoryReceipts.InventoryReceiptsController;

namespace SupermarketAPI.Tests.Epic3
{
    public class InventoryReceiptsApprovalTests
    {
        private MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .ConfigureWarnings(w => w.Ignore(InMemoryEventId.TransactionIgnoredWarning))
                .Options;

            return new MegaMartInventoryDbContext(options);
        }

        private InventoryReceiptsController CreateController(
            MegaMartInventoryDbContext context,
            IFcmNotificationService? fcmService = null,
            string? nameIdentifier = "10",
            string? customUserIdClaim = null,
            string role = "Admin")
        {
            var codeGeneratorMock = new Mock<IReceiptCodeGeneratorService>();
            var controller = new InventoryReceiptsController(context, codeGeneratorMock.Object, fcmService);

            var claims = new List<Claim> { new Claim(ClaimTypes.Role, role) };
            if (nameIdentifier != null)
                claims.Add(new Claim(ClaimTypes.NameIdentifier, nameIdentifier));
            if (customUserIdClaim != null)
                claims.Add(new Claim("userId", customUserIdClaim));

            var identity = new ClaimsIdentity(claims, "TestAuth");
            controller.ControllerContext = new ControllerContext
            {
                HttpContext = new DefaultHttpContext { User = new ClaimsPrincipal(identity) }
            };

            return controller;
        }

        private static Product CreateProduct(int id, string name, int stock, int minStock = 5, string sku = "SKU01")
        {
            return new Product
            {
                ProductId = id,
                ProductName = name,
                Sku = sku,
                StockQuantity = stock,
                MinStockLevel = minStock
            };
        }

        private static InventoryReceipt CreateReceipt(
      long id,
      string code,
      string type,
      string status,
      params (int productId, string productName, int qty)[] details)
        {
            return new InventoryReceipt
            {
                Id = id,
                ReceiptCode = code,
                ReceiptType = type,
                Status = status,
                ReceiptDetails = details.Select(d => new ReceiptDetail
                {
                    ProductId = d.productId,
                    ProductName = d.productName,
                    Sku = $"SKU{d.productId:00}", // <-- Thêm dòng này
                    Quantity = d.qty
                }).ToList()
            };
        }

        // =========================================================
        // NHÓM A: APPROVE RECEIPT (ST-3.04.2 & ST-3.04.4 & ST-4.03.3)
        // =========================================================

        [Fact]
        public void ApproveReceipt_HasAuthorizeRolesAttributeForManagers()
        {
            var method = typeof(InventoryReceiptsController).GetMethod(nameof(InventoryReceiptsController.ApproveReceipt));
            Assert.NotNull(method);

            var authAttrs = method!.GetCustomAttributes<AuthorizeAttribute>().ToList();
            Assert.Contains(authAttrs, a =>
                !string.IsNullOrEmpty(a.Roles) &&
                a.Roles.Contains("Admin") &&
                a.Roles.Contains("Manager"));
        }

        [Fact]
        public async Task ApproveReceipt_MissingUserIdClaim_ReturnsUnauthorized()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateController(context, nameIdentifier: null, customUserIdClaim: null);

            var result = await controller.ApproveReceipt(1);

            Assert.IsType<UnauthorizedObjectResult>(result);
        }

        [Theory]
        [InlineData("abc")]
        [InlineData("0")]
        [InlineData("-5")]
        public async Task ApproveReceipt_InvalidUserIdClaim_ReturnsUnauthorized(string badId)
        {
            using var context = CreateInMemoryContext();
            var controller = CreateController(context, nameIdentifier: badId);

            var result = await controller.ApproveReceipt(1);

            Assert.IsType<UnauthorizedObjectResult>(result);
        }

        [Fact]
        public async Task ApproveReceipt_ReceiptNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var result = await controller.ApproveReceipt(999);

            Assert.IsType<NotFoundObjectResult>(result);
        }

        [Theory]
        [InlineData("APPROVED")]
        [InlineData("REJECTED")]
        public async Task ApproveReceipt_WhenStatusIsNotPending_ReturnsBadRequest(string currentStatus)
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Sữa tươi", 10));
            context.InventoryReceipts.Add(CreateReceipt(1, "PN001", "INBOUND", currentStatus, (1, "Sữa tươi", 5)));
            await context.SaveChangesAsync();

            var controller = CreateController(context);
            var result = await controller.ApproveReceipt(1);

            Assert.IsType<BadRequestObjectResult>(result);
            var prod = await context.Products.FindAsync(1);
            Assert.Equal(10, prod!.StockQuantity);
        }

        [Fact]
        public async Task ApproveReceipt_ProductMissing_ReturnsBadRequestAndDoesNotApprove()
        {
            using var context = CreateInMemoryContext();
            context.InventoryReceipts.Add(CreateReceipt(1, "PN001", "INBOUND", "PENDING", (999, "Hàng đã xóa", 5)));
            await context.SaveChangesAsync();

            var controller = CreateController(context);
            var result = await controller.ApproveReceipt(1);

            Assert.IsType<BadRequestObjectResult>(result);
            var receipt = await context.InventoryReceipts.FindAsync(1L);
            Assert.Equal("PENDING", receipt!.Status);
        }

        [Fact]
        public async Task ApproveReceipt_OutboundInsufficientStock_ReturnsBadRequestAndKeepsStockUnchanged()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Bánh mì", stock: 3));
            context.InventoryReceipts.Add(CreateReceipt(1, "PX001", "OUTBOUND", "PENDING", (1, "Bánh mì", 5)));
            await context.SaveChangesAsync();

            var controller = CreateController(context);
            var result = await controller.ApproveReceipt(1);

            Assert.IsType<BadRequestObjectResult>(result);
            Assert.Equal(3, (await context.Products.FindAsync(1))!.StockQuantity);
            Assert.Equal("PENDING", (await context.InventoryReceipts.FindAsync(1L))!.Status);
        }

        [Fact]
        public async Task ApproveReceipt_InboundValid_AddsStockAndSetsApprovedMetadata()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Nước suối", stock: 20));
            context.InventoryReceipts.Add(CreateReceipt(1, "PN001", "INBOUND", "PENDING", (1, "Nước suối", 15)));
            await context.SaveChangesAsync();

            var controller = CreateController(context, nameIdentifier: "12");
            var result = await controller.ApproveReceipt(1);

            Assert.IsType<OkObjectResult>(result);
            var prod = await context.Products.FindAsync(1);
            var receipt = await context.InventoryReceipts.FindAsync(1L);
            Assert.Equal(35, prod!.StockQuantity);
            Assert.Equal("APPROVED", receipt!.Status);
            Assert.Equal(12, receipt.ApprovedBy);
            Assert.NotNull(receipt.ApprovedAt);
            Assert.NotNull(receipt.UpdatedAt);
        }

        [Fact]
        public async Task ApproveReceipt_OutboundAboveMinStock_SubtractsStockAndDoesNotSendFcm()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Nước ngọt", stock: 20, minStock: 5));
            context.InventoryReceipts.Add(CreateReceipt(1, "PX001", "OUTBOUND", "PENDING", (1, "Nước ngọt", 10)));
            await context.SaveChangesAsync();

            var fcmMock = new Mock<IFcmNotificationService>();
            var controller = CreateController(context, fcmService: fcmMock.Object);

            var result = await controller.ApproveReceipt(1);

            Assert.IsType<OkObjectResult>(result);
            Assert.Equal(10, (await context.Products.FindAsync(1))!.StockQuantity);
            Assert.Equal("APPROVED", (await context.InventoryReceipts.FindAsync(1L))!.Status);
            fcmMock.Verify(f => f.SendLowStockAlertAsync(
                It.IsAny<List<string>>(), It.IsAny<int>(), It.IsAny<string>(),
                It.IsAny<string>(), It.IsAny<int>(), It.IsAny<int>()), Times.Never);
        }

        [Fact]
        public async Task ApproveReceipt_OutboundReachesMinStock_SendsFcmOnlyToActiveAdminsWithToken()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Sữa đặc", stock: 10, minStock: 5, sku: "SD01"));
            context.InventoryReceipts.Add(CreateReceipt(1, "PX002", "OUTBOUND", "PENDING", (1, "Sữa đặc", 5)));
            context.Users.AddRange(
                new User { UserId = 1, FullName = "Admin Active", Phone_Email = "a1@test.com", PasswordHash = "h", Role = "Admin", Status = true, FcmToken = "token-admin-1" },
                new User { UserId = 2, FullName = "Admin Inactive", Phone_Email = "a2@test.com", PasswordHash = "h", Role = "Admin", Status = false, FcmToken = "token-inactive" },
                new User { UserId = 3, FullName = "Staff Active", Phone_Email = "s1@test.com", PasswordHash = "h", Role = "Staff", Status = true, FcmToken = "token-staff" }
            );
            await context.SaveChangesAsync();

            var fcmMock = new Mock<IFcmNotificationService>();
            var controller = CreateController(context, fcmService: fcmMock.Object);

            var result = await controller.ApproveReceipt(1);

            Assert.IsType<OkObjectResult>(result);
            Assert.Equal(5, (await context.Products.FindAsync(1))!.StockQuantity);
            fcmMock.Verify(f => f.SendLowStockAlertAsync(
                It.Is<List<string>>(tokens => tokens.Count == 1 && tokens.Contains("token-admin-1")),
                1, "Sữa đặc", "SD01", 5, 5), Times.Once);
        }

        [Fact]
        public async Task ApproveReceipt_UsesFallbackCustomUserIdClaim_WhenNameIdentifierMissing()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Kẹo", stock: 10));
            context.InventoryReceipts.Add(CreateReceipt(1, "PN002", "INBOUND", "PENDING", (1, "Kẹo", 2)));
            await context.SaveChangesAsync();

            var controller = CreateController(context, nameIdentifier: null, customUserIdClaim: "25");
            var result = await controller.ApproveReceipt(1);

            Assert.IsType<OkObjectResult>(result);
            Assert.Equal(25, (await context.InventoryReceipts.FindAsync(1L))!.ApprovedBy);
        }

        // =========================================================
        // NHÓM B: REJECT RECEIPT (ST-3.04.3)
        // =========================================================

        [Fact]
        public async Task RejectReceipt_MissingUserIdClaim_ReturnsUnauthorized()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateController(context, nameIdentifier: null, customUserIdClaim: null);

            var result = await controller.RejectReceipt(1, new RejectReceiptRequest { RejectionReason = "Sai số lượng" });

            Assert.IsType<UnauthorizedObjectResult>(result);
        }

        [Theory]
        [InlineData("")]
        [InlineData("   ")]
        [InlineData(null)]
        public async Task RejectReceipt_EmptyOrWhitespaceReason_ReturnsBadRequest(string? reason)
        {
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var result = await controller.RejectReceipt(1, new RejectReceiptRequest { RejectionReason = reason! });

            Assert.IsType<BadRequestObjectResult>(result);
        }

        [Fact]
        public async Task RejectReceipt_ReceiptNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var result = await controller.RejectReceipt(999, new RejectReceiptRequest { RejectionReason = "Không hợp lệ" });

            Assert.IsType<NotFoundObjectResult>(result);
        }

        [Theory]
        [InlineData("APPROVED")]
        [InlineData("REJECTED")]
        public async Task RejectReceipt_WhenStatusIsNotPending_ReturnsBadRequest(string currentStatus)
        {
            using var context = CreateInMemoryContext();
            context.InventoryReceipts.Add(CreateReceipt(1, "PX005", "OUTBOUND", currentStatus));
            await context.SaveChangesAsync();

            var controller = CreateController(context);
            var result = await controller.RejectReceipt(1, new RejectReceiptRequest { RejectionReason = "Test" });

            Assert.IsType<BadRequestObjectResult>(result);
        }

        [Fact]
        public async Task RejectReceipt_InboundValid_SetsRejectedTrimsReasonAndDoesNotChangeStock()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Gạo ST25", stock: 50));
            context.InventoryReceipts.Add(CreateReceipt(1, "PN010", "INBOUND", "PENDING", (1, "Gạo ST25", 20)));
            await context.SaveChangesAsync();

            var controller = CreateController(context, nameIdentifier: "15");
            var result = await controller.RejectReceipt(1, new RejectReceiptRequest { RejectionReason = "  Chứng từ chưa đủ chữ ký  " });

            Assert.IsType<OkObjectResult>(result);
            var prod = await context.Products.FindAsync(1);
            var receipt = await context.InventoryReceipts.FindAsync(1L);
            Assert.Equal(50, prod!.StockQuantity);
            Assert.Equal("REJECTED", receipt!.Status);
            Assert.Equal("Chứng từ chưa đủ chữ ký", receipt.RejectionReason);
            Assert.Equal(15, receipt.ApprovedBy);
            Assert.NotNull(receipt.ApprovedAt);
            Assert.NotNull(receipt.UpdatedAt);
        }

        [Fact]
        public async Task RejectReceipt_OutboundValid_SetsRejectedAndDoesNotChangeStock()
        {
            using var context = CreateInMemoryContext();
            context.Products.Add(CreateProduct(1, "Dầu ăn", stock: 30));
            context.InventoryReceipts.Add(CreateReceipt(1, "PX010", "OUTBOUND", "PENDING", (1, "Dầu ăn", 10)));
            await context.SaveChangesAsync();

            var controller = CreateController(context, nameIdentifier: null, customUserIdClaim: "18");
            var result = await controller.RejectReceipt(1, new RejectReceiptRequest { RejectionReason = "Hủy đơn giao" });

            Assert.IsType<OkObjectResult>(result);
            Assert.Equal(30, (await context.Products.FindAsync(1))!.StockQuantity);
            var receipt = await context.InventoryReceipts.FindAsync(1L);
            Assert.Equal("REJECTED", receipt!.Status);
            Assert.Equal(18, receipt.ApprovedBy);
        }
    }
}