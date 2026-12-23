using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.StocktakeSession;
using SupermarketAPI.Models;
using SupermarketAPI.Models.Auth;
using Xunit;

namespace SupermarketAPI.Tests.Epic4.US402
{
    public class StocktakeActualQtyTests
    {
        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .Options;

            return new MegaMartInventoryDbContext(options);
        }

        private static async Task<StocktakeSession> SeedSessionAsync(
            MegaMartInventoryDbContext context,
            string status = "Open",
            int? actualQtyItem1 = null,
            int? actualQtyItem2 = null)
        {
            var user = new User
            {
                UserId = 1,
                FullName = "Admin Test",
                Phone_Email = "admin@megamart.vn",
                PasswordHash = "hash",
                Role = "Admin",
                Status = true
            };

            var category = new Category
            {
                CategoryId = 1,
                CategoryName = "Đồ uống"
            };

            var product1 = new Product
            {
                ProductId = 10,
                Sku = "SP010",
                ProductName = "Sữa tươi 1L",
                Barcode = "8930001",
                Unit = "Hộp",
                CategoryId = 1,
                StockQuantity = 50,
                MinStockLevel = 10,
                ImportPrice = 25000,
                SellingPrice = 32000,
                Status = true
            };

            var product2 = new Product
            {
                ProductId = 20,
                Sku = "SP020",
                ProductName = "Nước suối 500ml",
                Barcode = "8930002",
                Unit = "Chai",
                CategoryId = 1,
                StockQuantity = 100,
                MinStockLevel = 20,
                ImportPrice = 3000,
                SellingPrice = 5000,
                Status = true
            };

            var session = new StocktakeSession
            {
                SessionId = 1,
                Code = "KK-20261223-01",
                Name = "Kiểm kho tháng 12",
                Status = status,
                CreatedBy = user.UserId,
                CreatedAt = DateTime.Now,
                StocktakeDetails = new List<StocktakeDetail>
                {
                    new()
                    {
                        DetailId = 101,
                        SessionId = 1,
                        ProductId = product1.ProductId,
                        Sku = product1.Sku,
                        ProductName = product1.ProductName,
                        SystemQuantity = 50,
                        ActualQuantity = actualQtyItem1
                    },
                    new()
                    {
                        DetailId = 102,
                        SessionId = 1,
                        ProductId = product2.ProductId,
                        Sku = product2.Sku,
                        ProductName = product2.ProductName,
                        SystemQuantity = 100,
                        ActualQuantity = actualQtyItem2
                    }
                }
            };

            context.Users.Add(user);
            context.Categories.Add(category);
            context.Products.AddRange(product1, product2);
            context.StocktakeSessions.Add(session);
            await context.SaveChangesAsync();

            return session;
        }

        // ---------------------------------------------------------------------
        // 1. GetSessionDetails (ST-4.02.1)
        // ---------------------------------------------------------------------

        [Fact]
        public async Task GetSessionDetails_SessionExists_ReturnsOkWithItemsAndDifference()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open", actualQtyItem1: 45, actualQtyItem2: null);
            var controller = new StocktakeSessionsController(context);

            var result = await controller.GetSessionDetails(1);

            var okResult = Assert.IsType<OkObjectResult>(result);
            var response = Assert.IsType<StocktakeSessionItemsResponseDto>(okResult.Value);
            Assert.Equal(1, response.SessionId);
            Assert.Equal(2, response.Items.Count);

            var item1 = response.Items.First(i => i.ProductId == 10);
            Assert.Equal(50, item1.ExpectedQty);
            Assert.Equal(45, item1.ActualQty);
            Assert.Equal(-5, item1.Difference);
            Assert.Equal("8930001", item1.Barcode);
            Assert.Equal("Hộp", item1.Unit);
        }

        [Fact]
        public async Task GetSessionDetails_SessionNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = new StocktakeSessionsController(context);

            var result = await controller.GetSessionDetails(999);

            Assert.IsType<NotFoundObjectResult>(result);
        }

        // ---------------------------------------------------------------------
        // 2. UpdateActualQuantity (ST-4.02.2)
        // ---------------------------------------------------------------------

        [Fact]
        public async Task UpdateActualQuantity_ValidInput_UpdatesActualQtyAndNote()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open");
            var controller = new StocktakeSessionsController(context);

            var request = new UpdateStocktakeQtyRequest
            {
                Items = new List<StocktakeItemQtyInput>
                {
                    new() { ProductId = 10, ActualQty = 48, Note = "  Thiếu 2 hộp  " },
                    new() { ProductId = 20, ActualQty = 0, Note = "Hết hàng" }
                }
            };

            var result = await controller.UpdateActualQuantity(1, request);

            Assert.IsType<OkObjectResult>(result);
            var detail1 = await context.StocktakeDetails.FirstAsync(d => d.ProductId == 10);
            var detail2 = await context.StocktakeDetails.FirstAsync(d => d.ProductId == 20);
            Assert.Equal(48, detail1.ActualQuantity);
            Assert.Equal("Thiếu 2 hộp", detail1.Note);
            Assert.Equal(0, detail2.ActualQuantity);
            Assert.Equal("Hết hàng", detail2.Note);
        }

        [Fact]
        public async Task UpdateActualQuantity_SessionNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = new StocktakeSessionsController(context);

            var request = new UpdateStocktakeQtyRequest
            {
                Items = new List<StocktakeItemQtyInput> { new() { ProductId = 10, ActualQty = 5 } }
            };

            var result = await controller.UpdateActualQuantity(999, request);

            Assert.IsType<NotFoundObjectResult>(result);
        }

        [Fact]
        public async Task UpdateActualQuantity_SessionClosed_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Closed", actualQtyItem1: 50, actualQtyItem2: 100);
            var controller = new StocktakeSessionsController(context);

            var request = new UpdateStocktakeQtyRequest
            {
                Items = new List<StocktakeItemQtyInput> { new() { ProductId = 10, ActualQty = 49 } }
            };

            var result = await controller.UpdateActualQuantity(1, request);

            Assert.IsType<BadRequestObjectResult>(result);
        }

        [Fact]
        public async Task UpdateActualQuantity_EmptyItems_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open");
            var controller = new StocktakeSessionsController(context);

            var request = new UpdateStocktakeQtyRequest { Items = new List<StocktakeItemQtyInput>() };

            var result = await controller.UpdateActualQuantity(1, request);

            Assert.IsType<BadRequestObjectResult>(result);
        }

        [Fact]
        public async Task UpdateActualQuantity_NegativeQty_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open");
            var controller = new StocktakeSessionsController(context);

            var request = new UpdateStocktakeQtyRequest
            {
                Items = new List<StocktakeItemQtyInput> { new() { ProductId = 10, ActualQty = -1 } }
            };

            var result = await controller.UpdateActualQuantity(1, request);

            Assert.IsType<BadRequestObjectResult>(result);
        }

        [Fact]
        public async Task UpdateActualQuantity_ProductNotInSession_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open");
            var controller = new StocktakeSessionsController(context);

            var request = new UpdateStocktakeQtyRequest
            {
                Items = new List<StocktakeItemQtyInput> { new() { ProductId = 9999, ActualQty = 5 } }
            };

            var result = await controller.UpdateActualQuantity(1, request);

            Assert.IsType<BadRequestObjectResult>(result);
        }

        // ---------------------------------------------------------------------
        // 3. CompleteSession (ST-4.02.3)
        // ---------------------------------------------------------------------

        [Fact]
        public async Task CompleteSession_AllItemsCounted_ClosesSessionAndSetsCompletedAt()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open", actualQtyItem1: 48, actualQtyItem2: 100);
            var controller = new StocktakeSessionsController(context);

            var result = await controller.CompleteSession(1);

            Assert.IsType<OkObjectResult>(result);
            var updatedSession = await context.StocktakeSessions.FirstAsync(s => s.SessionId == 1);
            Assert.Equal("Closed", updatedSession.Status);
            Assert.NotNull(updatedSession.CompletedAt);
        }

        [Fact]
        public async Task CompleteSession_HasUncountedItems_ReturnsBadRequestAndRemainsOpen()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Open", actualQtyItem1: 48, actualQtyItem2: null);
            var controller = new StocktakeSessionsController(context);

            var result = await controller.CompleteSession(1);

            Assert.IsType<BadRequestObjectResult>(result);
            var session = await context.StocktakeSessions.FirstAsync(s => s.SessionId == 1);
            Assert.Equal("Open", session.Status);
            Assert.Null(session.CompletedAt);
        }

        [Fact]
        public async Task CompleteSession_AlreadyClosed_ReturnsBadRequest()
        {
            using var context = CreateInMemoryContext();
            await SeedSessionAsync(context, status: "Closed", actualQtyItem1: 50, actualQtyItem2: 100);
            var controller = new StocktakeSessionsController(context);

            var result = await controller.CompleteSession(1);

            Assert.IsType<BadRequestObjectResult>(result);
        }

        [Fact]
        public async Task CompleteSession_SessionNotFound_ReturnsNotFound()
        {
            using var context = CreateInMemoryContext();
            var controller = new StocktakeSessionsController(context);

            var result = await controller.CompleteSession(999);

            Assert.IsType<NotFoundObjectResult>(result);
        }
    }
}