using System;
using System.Collections.Generic;
using System.Security.Claims;
using System.Text;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Controllers.InventoryReceipts;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.InventoryReceipt;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.Models;
using SupermarketAPI.Services;

namespace SupermarketAPI.Tests.Epic3
{
    public class ExportReceiptUnitTests
    {
        private sealed class FakeReceiptCodeGeneratorService : IReceiptCodeGeneratorService
        {
            public Task<string> GenerateReceiptCodeAsync(string receiptType, DateTime? date = null)
            {
                var targetDate = date ?? DateTime.Now;
                return Task.FromResult($"{receiptType}-{targetDate:yyyyMMdd}-001");
            }
        }

        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .Options;

            var context = new MegaMartInventoryDbContext(options);

            context.Products.AddRange(
                new Product
                {
                    ProductId = 1,
                    CategoryId = 1,
                    ProductName = "Sữa tắm Dove",
                    Sku = "SKU-DOVE-01",
                    Barcode = "4800888210401",
                    Unit = "Tuýp",
                    ImportPrice = 11000m,
                    SellingPrice = 12000m,
                    StockQuantity = 15,
                    MinStockLevel = 5,
                    Status = true,
                    CreatedAt = DateTime.UtcNow,
                    UpdatedAt = DateTime.UtcNow
                },
                new Product
                {
                    ProductId = 2,
                    CategoryId = 1,
                    ProductName = "Nước rửa chén Sunlight",
                    Sku = "SKU-SUN-02",
                    Barcode = "8934868123456",
                    Unit = "Chai",
                    ImportPrice = 20000m,
                    SellingPrice = 25000m,
                    StockQuantity = 30,
                    MinStockLevel = 10,
                    Status = true,
                    CreatedAt = DateTime.UtcNow,
                    UpdatedAt = DateTime.UtcNow
                }
            );

            context.SaveChanges();
            return context;
        }

        private static InventoryReceiptsController CreateController(
            MegaMartInventoryDbContext context,
            int? authenticatedUserId = 2)
        {
            var controller = new InventoryReceiptsController(
                context,
                new FakeReceiptCodeGeneratorService()
            );

            var claims = new List<Claim>();
            if (authenticatedUserId.HasValue)
            {
                claims.Add(new Claim(ClaimTypes.NameIdentifier, authenticatedUserId.Value.ToString()));
            }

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
        public async Task UT_EXP_01_CreateExportReceipt_WhenValidRequest_CreatesPendingReceiptWithoutDeductingStock()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context, authenticatedUserId: 2);

            var request = new CreateExportReceiptRequest
            {
                DestinationArea = "  Quầy kệ A1-A3  ",
                Note = "  Xuất bổ sung cuối tuần  ",
                Items = new List<ExportReceiptItemDto>
                {
                    new ExportReceiptItemDto { ProductId = 1, Quantity = 5 },
                    new ExportReceiptItemDto { ProductId = 2, Quantity = 10 }
                }
            };

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert HTTP Response
            var objectResult = Assert.IsType<ObjectResult>(result);
            Assert.Equal(201, objectResult.StatusCode);

            var apiResponse = Assert.IsType<ApiResponse<InventoryReceiptResponse>>(objectResult.Value);
            Assert.True(apiResponse.Success);
            Assert.NotNull(apiResponse.Data);
            Assert.StartsWith("PX-", apiResponse.Data!.ReceiptCode);
            Assert.Equal("OUTBOUND", apiResponse.Data.ReceiptType);
            Assert.Equal("PENDING", apiResponse.Data.Status);
            Assert.Equal("Quầy kệ A1-A3", apiResponse.Data.DestinationLocation);
            Assert.Equal("Xuất bổ sung cuối tuần", apiResponse.Data.Note);
            Assert.Equal(2, apiResponse.Data.CreatedBy);
            Assert.Equal(2, apiResponse.Data.TotalItems);
            Assert.Equal(15, apiResponse.Data.TotalQuantity);

            // Assert Database State: Phiếu đã lưu nhưng tồn kho chưa bị trừ vì đang Pending
            var savedReceipt = await context.InventoryReceipts
                .Include(r => r.ReceiptDetails)
                .FirstOrDefaultAsync();
            Assert.NotNull(savedReceipt);
            Assert.Equal(2, savedReceipt!.ReceiptDetails.Count);

            var product1 = await context.Products.FindAsync(1);
            var product2 = await context.Products.FindAsync(2);
            Assert.Equal(15, product1!.StockQuantity); // Vẫn giữ nguyên 15
            Assert.Equal(30, product2!.StockQuantity); // Vẫn giữ nguyên 30
        }

        [Fact]
        public async Task UT_EXP_02_CreateExportReceipt_WhenDuplicateProductIdsInItems_GroupsQuantitiesTogether()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var request = new CreateExportReceiptRequest
            {
                DestinationArea = "Quầy mỹ phẩm",
                Items = new List<ExportReceiptItemDto>
                {
                    new ExportReceiptItemDto { ProductId = 1, Quantity = 3 },
                    new ExportReceiptItemDto { ProductId = 1, Quantity = 4 }
                }
            };

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert
            var objectResult = Assert.IsType<ObjectResult>(result);
            Assert.Equal(201, objectResult.StatusCode);

            var apiResponse = Assert.IsType<ApiResponse<InventoryReceiptResponse>>(objectResult.Value);
            Assert.Equal(1, apiResponse.Data!.TotalItems);
            Assert.Equal(7, apiResponse.Data.TotalQuantity);
            Assert.Single(apiResponse.Data.Details);
            Assert.Equal(7, apiResponse.Data.Details.First().Quantity);
        }

        [Fact]
        public async Task UT_EXP_03_CreateExportReceipt_WhenGroupedQuantityExceedsStock_ReturnsBadRequest()
        {
            // Arrange: SP 1 có tồn kho = 15, chia làm 2 dòng (8 + 9 = 17 > 15)
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var request = new CreateExportReceiptRequest
            {
                DestinationArea = "Quầy kệ B2",
                Items = new List<ExportReceiptItemDto>
                {
                    new ExportReceiptItemDto { ProductId = 1, Quantity = 8 },
                    new ExportReceiptItemDto { ProductId = 1, Quantity = 9 }
                }
            };

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var apiResponse = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(apiResponse.Success);
            Assert.Contains("vượt quá tồn kho khả dụng", apiResponse.Message);
            Assert.Empty(context.InventoryReceipts);
        }

        [Fact]
        public async Task UT_EXP_04_CreateExportReceipt_WhenProductDoesNotExist_ReturnsBadRequest()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var request = new CreateExportReceiptRequest
            {
                DestinationArea = "Quầy kệ C1",
                Items = new List<ExportReceiptItemDto>
                {
                    new ExportReceiptItemDto { ProductId = 999, Quantity = 1 }
                }
            };

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var apiResponse = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(apiResponse.Success);
            Assert.Equal("Sản phẩm ID = 999 không tồn tại trong hệ thống!", apiResponse.Message);
        }

        [Fact]
        public async Task UT_EXP_05_CreateExportReceipt_WhenSingleItemQuantityExceedsStock_ReturnsBadRequest()
        {
            // Arrange: SP 1 tồn kho = 15, yêu cầu xuất = 20
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            var request = new CreateExportReceiptRequest
            {
                DestinationArea = "Quầy kệ D1",
                Items = new List<ExportReceiptItemDto>
                {
                    new ExportReceiptItemDto { ProductId = 1, Quantity = 20 }
                }
            };

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var apiResponse = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(apiResponse.Success);
            Assert.Contains("vượt quá tồn kho khả dụng", apiResponse.Message);
        }

        [Fact]
        public async Task UT_EXP_06_CreateExportReceipt_WhenUserClaimMissing_FallsBackToDefaultUserId1()
        {
            // Arrange: Token không chứa claim NameIdentifier
            using var context = CreateInMemoryContext();
            var controller = CreateController(context, authenticatedUserId: null);

            var request = new CreateExportReceiptRequest
            {
                DestinationArea = "Quầy thu ngân",
                Items = new List<ExportReceiptItemDto>
                {
                    new ExportReceiptItemDto { ProductId = 2, Quantity = 2 }
                }
            };

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert
            var objectResult = Assert.IsType<ObjectResult>(result);
            Assert.Equal(201, objectResult.StatusCode);

            var apiResponse = Assert.IsType<ApiResponse<InventoryReceiptResponse>>(objectResult.Value);
            Assert.Equal(1, apiResponse.Data!.CreatedBy);
        }

        [Fact]
        public async Task UT_EXP_07_CreateExportReceipt_WhenModelStateIsInvalid_ReturnsBadRequest()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);
            controller.ModelState.AddModelError("DestinationArea", "Vui lòng chọn Khu vực / Quầy kệ nhận hàng");

            var request = new CreateExportReceiptRequest();

            // Act
            var result = await controller.CreateExportReceipt(request);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var apiResponse = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(apiResponse.Success);
            Assert.Equal("Dữ liệu phiếu xuất không hợp lệ!", apiResponse.Message);
        }
    }
}
