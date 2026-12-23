using System;
using System.IO;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.FileProviders;
using SupermarketAPI.Controllers.Products;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.Models;
using Xunit;

namespace SupermarketAPI.Tests.Epic3
{
    public class BarcodeContinute
    {
        private sealed class FakeWebHostEnvironment : IWebHostEnvironment
        {
            public string EnvironmentName { get; set; } = "Testing";
            public string ApplicationName { get; set; } = "SupermarketAPI";
            public string WebRootPath { get; set; } = Path.GetTempPath();
            public IFileProvider WebRootFileProvider { get; set; } = new NullFileProvider();
            public string ContentRootPath { get; set; } = Path.GetTempPath();
            public IFileProvider ContentRootFileProvider { get; set; } = new NullFileProvider();
        }

        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .Options;

            return new MegaMartInventoryDbContext(options);
        }

        private static ProductsController CreateProductsController(MegaMartInventoryDbContext context)
        {
            return new ProductsController(context, new FakeWebHostEnvironment());
        }

        // ST-3.02.5: Tra cứu thành công theo Barcode (có trim khoảng trắng)
        [Fact]
        public async Task GetProductByBarcode_WhenBarcodeExistsAndActive_ReturnsOkWithProductInfo()
        {
            using var context = CreateInMemoryContext();

            // 1. Thêm Category trước
            var category = new Category
            {
                CategoryId = 1,
                CategoryName = "Đồ uống"
            };
            context.Categories.Add(category);

            // 2. Gán CategoryId = 1 cho Product
            context.Products.Add(new Product
            {
                ProductId = 1,
                ProductName = "Sữa tươi Vinamilk 1L",
                Sku = "SUA-001",
                Barcode = "8934563138165",
                CategoryId = 1,
                Unit = "Hộp",
                StockQuantity = 25,
                MinStockLevel = 5,
                ImportPrice = 25000m,
                SellingPrice = 32000m,
                Status = true
            });
            await context.SaveChangesAsync();

            var controller = CreateProductsController(context);

            var result = await controller.GetProductByBarcode("  8934563138165  ");

            var okResult = Assert.IsType<OkObjectResult>(result);
            Assert.Equal(200, okResult.StatusCode);

            var data = okResult.Value!;
            Assert.Equal(1, data.GetType().GetProperty("id")?.GetValue(data));
            Assert.Equal("Sữa tươi Vinamilk 1L", data.GetType().GetProperty("name")?.GetValue(data));
            Assert.Equal(25, data.GetType().GetProperty("stock")?.GetValue(data));
            Assert.Equal(true, data.GetType().GetProperty("status")?.GetValue(data));
        }
        // ST-3.02.5: Tra cứu thành công theo SKU & bật cờ isWarning khi tồn <= min
        [Fact]
        
        public async Task GetProductByBarcode_WhenMatchedBySkuAndLowStock_ReturnsOkWithWarning()
        {
            using var context = CreateInMemoryContext();

            context.Categories.Add(new Category
            {
                CategoryId = 1,
                CategoryName = "Thực phẩm khô"
            });

            context.Products.Add(new Product
            {
                ProductId = 2,
                ProductName = "Mì Hảo Hảo",
                Sku = "MI-001",
                Barcode = null,
                CategoryId = 1,
                Unit = "Gói",
                StockQuantity = 3,
                MinStockLevel = 10,
                Status = true
            });
            await context.SaveChangesAsync();

            var controller = CreateProductsController(context);

            var result = await controller.GetProductByBarcode("MI-001");

            var okResult = Assert.IsType<OkObjectResult>(result);
            var data = okResult.Value!;
            Assert.Equal(true, data.GetType().GetProperty("isWarning")?.GetValue(data));
        }
        // ST-3.02.6: Mã vạch rỗng / chỉ toàn khoảng trắng -> 400
        [Fact]
        public async Task GetProductByBarcode_WhenBarcodeIsBlank_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateProductsController(context);

            var result = await controller.GetProductByBarcode("   ");

            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            Assert.Equal(400, badRequest.StatusCode);
        }

        // ST-3.02.6: Không tìm thấy mã vạch -> 404
        [Fact]
        public async Task GetProductByBarcode_WhenBarcodeNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = CreateProductsController(context);

            var result = await controller.GetProductByBarcode("0000000000000");

            var notFound = Assert.IsType<NotFoundObjectResult>(result);
            Assert.Equal(404, notFound.StatusCode);
        }

        // ST-3.02.6: Sản phẩm ngừng kinh doanh -> 400 + INACTIVE_PRODUCT
        [Fact]
        public async Task GetProductByBarcode_WhenProductIsInactive_ReturnsBadRequestWithErrorCode()
        {
            using var context = CreateInMemoryContext();

            // Thêm Category trước để EF Core InMemory khớp được navigation property
            context.Categories.Add(new Category
            {
                CategoryId = 1,
                CategoryName = "Bánh kẹo"
            });

            context.Products.Add(new Product
            {
                ProductId = 3,
                ProductName = "Bánh đã ngừng bán",
                Sku = "BANH-001",
                Barcode = "8938505974192",
                CategoryId = 1,
                Unit = "Gói",
                StockQuantity = 10,
                MinStockLevel = 2,
                Status = false
            });
            await context.SaveChangesAsync();

            var controller = CreateProductsController(context);

            var result = await controller.GetProductByBarcode("8938505974192");

            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            Assert.Equal(400, badRequest.StatusCode);

            var data = badRequest.Value!;
            Assert.Equal("INACTIVE_PRODUCT", data.GetType().GetProperty("errorCode")?.GetValue(data));
        }
    }
}