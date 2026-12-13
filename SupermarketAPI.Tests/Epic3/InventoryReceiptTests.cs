using System;
using System.Collections.Generic;
using System.Linq;
using System.Security.Claims;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Controllers.InventoryReceipts;
using SupermarketAPI.Controllers.Suppliers;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.InventoryReceipt;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.DTOs.Supplier;
using SupermarketAPI.Models;
using SupermarketAPI.Models.Auth;
using SupermarketAPI.Services;
using Xunit;

namespace SupermarketAPI.Tests.Epic3
{
    public class InventoryReceiptTests : IDisposable
    {
        private readonly MegaMartInventoryDbContext _context;

        public InventoryReceiptTests()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .Options;

            _context = new MegaMartInventoryDbContext(options);
            SeedBaseData();
        }

        private void SeedBaseData()
        {
            _context.Users.Add(new User
            {
                UserId = 1,
                FullName = "Nguyen Van Nam",
                Phone_Email = "nam@megamart.vn",
                PasswordHash = "123456",
                Role = "Manager",
                Status = true
            });

            _context.Categories.Add(new Category
            {
                CategoryId = 1,
                CategoryName = "Đồ uống"
            });

            _context.Suppliers.AddRange(
                new Supplier
                {
                    SupplierId = 1,
                    SupplierName = "Công ty CP Vinamilk",
                    ContactName = "Nguyễn A",
                    Phone = "0901234567",
                    Address = "TP.HCM"
                },
                new Supplier
                {
                    SupplierId = 2,
                    SupplierName = "Công ty TNHH Coca-Cola",
                    ContactName = "Trần B",
                    Phone = "0907654321",
                    Address = "Hà Nội"
                }
            );

            _context.Products.Add(new Product
            {
                ProductId = 1,
                CategoryId = 1,
                ProductName = "Sữa tươi Vinamilk 1L",
                Sku = "SKU-VNM-001",
                ImportPrice = 25000m,
                SellingPrice = 32000m,
                StockQuantity = 50,
                MinStockLevel = 10,
                Status = true
            });

            _context.SaveChanges();
        }

        public void Dispose()
        {
            _context.Database.EnsureDeleted();
            _context.Dispose();
        }

        private static InventoryReceiptsController CreateReceiptsController(
            MegaMartInventoryDbContext context,
            int userId = 1)
        {
            var service = new ReceiptCodeGeneratorService(context);
            var controller = new InventoryReceiptsController(context, service);

            var claims = new List<Claim>
            {
                new Claim(ClaimTypes.NameIdentifier, userId.ToString()),
                new Claim(ClaimTypes.Role, "Manager")
            };
            var identity = new ClaimsIdentity(claims, "TestAuth");
            controller.ControllerContext = new ControllerContext
            {
                HttpContext = new DefaultHttpContext { User = new ClaimsPrincipal(identity) }
            };

            return controller;
        }

        [Fact]
        public async Task GenerateReceiptCode_InboundAndOutbound_FormatsAndIncrementsCorrectly()
        {
            var service = new ReceiptCodeGeneratorService(_context);
            var testDate = new DateTime(2026, 12, 1);

            var firstInbound = await service.GenerateReceiptCodeAsync("INBOUND", testDate);
            Assert.Equal("PNK-20261201-001", firstInbound);

            _context.InventoryReceipts.Add(new InventoryReceipt
            {
                ReceiptCode = firstInbound,
                ReceiptType = "INBOUND",
                Status = "PENDING",
                CreatedBy = 1,
                TotalItems = 1,
                TotalQuantity = 5
            });
            await _context.SaveChangesAsync();

            var secondInbound = await service.GenerateReceiptCodeAsync("INBOUND", testDate);
            Assert.Equal("PNK-20261201-002", secondInbound);

            var firstOutbound = await service.GenerateReceiptCodeAsync("OUTBOUND", testDate);
            Assert.Equal("PXK-20261201-001", firstOutbound);
        }

        [Fact]
        public async Task GenerateReceiptCode_InvalidType_ThrowsArgumentException()
        {
            var service = new ReceiptCodeGeneratorService(_context);
            await Assert.ThrowsAsync<ArgumentException>(() =>
                service.GenerateReceiptCodeAsync("TRANSFER"));
        }

        [Fact]
        public async Task GetNextReceiptCode_ReturnsNextCodeForRequestedType()
        {
            var controller = CreateReceiptsController(_context);
            var datePrefix = $"PNK-{DateTime.Now:yyyyMMdd}-";
            _context.InventoryReceipts.Add(new InventoryReceipt
            {
                ReceiptCode = $"{datePrefix}004",
                ReceiptType = "INBOUND",
                Status = "PENDING",
                CreatedBy = 1,
                TotalItems = 1,
                TotalQuantity = 1
            });
            await _context.SaveChangesAsync();

            var result = await controller.GetNextReceiptCode("inbound");

            var okResult = Assert.IsType<OkObjectResult>(result);
            var response = Assert.IsType<ApiResponse<string>>(okResult.Value);
            Assert.Equal($"{datePrefix}005", response.Data);
        }

        [Fact]
        public async Task GetSuppliers_ReturnsAllAndSupportsSearch()
        {
            var controller = new SuppliersController(_context);

            var allResult = await controller.GetSuppliers(null) as OkObjectResult;
            Assert.NotNull(allResult);
            var allResponse = Assert.IsType<ApiResponse<List<SupplierResponse>>>(allResult.Value);
            Assert.True(allResponse.Success);
            Assert.Equal(2, allResponse.Data!.Count);

            var searchResult = await controller.GetSuppliers("Vinamilk") as OkObjectResult;
            Assert.NotNull(searchResult);
            var searchResponse = Assert.IsType<ApiResponse<List<SupplierResponse>>>(searchResult.Value);
            Assert.Single(searchResponse.Data!);
            Assert.Equal("Công ty CP Vinamilk", searchResponse.Data![0].SupplierName);
        }

        [Fact]
        public async Task CreateReceipt_Inbound_SavesPendingAndDoesNotChangeStock()
        {
            var controller = CreateReceiptsController(_context);

            var request = new CreateInventoryReceiptRequest
            {
                ReceiptType = "INBOUND",
                SupplierId = 1,
                DestinationLocation = "Khu A - Kệ 1",
                Note = "Nhập hàng đầu tuần",
                Details = new List<CreateReceiptDetailRequest>
                {
                    new CreateReceiptDetailRequest
                    {
                        ProductId = 1,
                        Quantity = 20,
                        UnitPrice = 24000m,
                        ExpiryDate = new DateOnly(2027, 6, 30)
                    }
                }
            };

            var actionResult = await controller.CreateReceipt(request) as ObjectResult;
            Assert.NotNull(actionResult);
            Assert.Equal(201, actionResult.StatusCode);

            var apiResponse = Assert.IsType<ApiResponse<InventoryReceiptResponse>>(actionResult.Value);
            Assert.True(apiResponse.Success);
            Assert.Equal("PENDING", apiResponse.Data!.Status);
            Assert.Equal("INBOUND", apiResponse.Data.ReceiptType);
            Assert.StartsWith("PNK-", apiResponse.Data.ReceiptCode);
            Assert.Equal(1, apiResponse.Data.TotalItems);
            Assert.Equal(20, apiResponse.Data.TotalQuantity);
            Assert.Single(apiResponse.Data.Details);
            Assert.Equal(50, apiResponse.Data.Details[0].AvailableStock);

            // Tồn kho thực tế không bị thay đổi khi phiếu ở trạng thái PENDING
            var product = await _context.Products.FindAsync(1);
            Assert.Equal(50, product!.StockQuantity);
        }

        [Fact]
        public async Task CreateReceipt_Inbound_RejectsZeroUnitPrice()
        {
            var controller = CreateReceiptsController(_context);
            var request = new CreateInventoryReceiptRequest
            {
                ReceiptType = "INBOUND",
                SupplierId = 1,
                Details = new List<CreateReceiptDetailRequest>
                {
                    new CreateReceiptDetailRequest
                    {
                        ProductId = 1,
                        Quantity = 1,
                        UnitPrice = 0m
                    }
                }
            };

            var result = await controller.CreateReceipt(request);

            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.Contains("phải lớn hơn 0", response.Message);
            Assert.Empty(_context.InventoryReceipts);
        }

        [Fact]
        public async Task CreateReceipt_Outbound_SavesPendingAndValidatesStock()
        {
            var controller = CreateReceiptsController(_context);

            var validRequest = new CreateInventoryReceiptRequest
            {
                ReceiptType = "OUTBOUND",
                DestinationLocation = "Quầy bán lẻ 2",
                Details = new List<CreateReceiptDetailRequest>
                {
                    new CreateReceiptDetailRequest
                    {
                        Sku = "SKU-VNM-001",
                        Quantity = 10
                    }
                }
            };

            var actionResult = await controller.CreateReceipt(validRequest) as ObjectResult;
            Assert.NotNull(actionResult);
            Assert.Equal(201, actionResult.StatusCode);

            var apiResponse = Assert.IsType<ApiResponse<InventoryReceiptResponse>>(actionResult.Value);
            Assert.Equal("PENDING", apiResponse.Data!.Status);
            Assert.StartsWith("PXK-", apiResponse.Data.ReceiptCode);

            // Tồn kho thực tế vẫn giữ nguyên 50
            var product = await _context.Products.FindAsync(1);
            Assert.Equal(50, product!.StockQuantity);

            // Xuất vượt tồn kho -> 400 BadRequest
            var overStockRequest = new CreateInventoryReceiptRequest
            {
                ReceiptType = "OUTBOUND",
                Details = new List<CreateReceiptDetailRequest>
                {
                    new CreateReceiptDetailRequest
                    {
                        ProductId = 1,
                        Quantity = 100
                    }
                }
            };

            var badResult = await controller.CreateReceipt(overStockRequest) as BadRequestObjectResult;
            Assert.NotNull(badResult);
        }
    }
}
