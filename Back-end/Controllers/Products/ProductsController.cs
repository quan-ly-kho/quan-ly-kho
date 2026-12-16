using System;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.Models;
using System.Text.RegularExpressions;
namespace SupermarketAPI.Controllers.Products
{
    [ApiController]
    [Route("api/v1/products")]
    [Authorize]
    public class ProductsController : ControllerBase
    {
        private readonly MegaMartInventoryDbContext _context;
        private readonly IWebHostEnvironment _env;

        public ProductsController(MegaMartInventoryDbContext context, IWebHostEnvironment env)
        {
            _context = context;
            _env = env;
        }

        /// <summary>
        /// ST-2.01.4: Lấy danh sách sản phẩm (Mới nhất lên đầu, lọc sản phẩm đang kinh doanh)
        /// </summary>
        [HttpGet]
        public async Task<IActionResult> GetProducts([FromQuery] string? search = null)
        {
            var query = _context.Products
                .Where(p => p.Status == true) // Chỉ lấy các sản phẩm đang kinh doanh
                .AsNoTracking();

            if (!string.IsNullOrWhiteSpace(search))
            {
                var keyword = search.Trim();
                query = query.Where(p =>
                    p.ProductName.Contains(keyword) ||
                    p.Sku.Contains(keyword) ||
                    (p.Barcode != null && p.Barcode.Contains(keyword))
                );
            }

            var products = await query
                .OrderByDescending(p => p.CreatedAt) // Sắp xếp sản phẩm mới tạo lên đầu
                .Select(p => new ProductResponse
                {
                    Id = p.ProductId,
                    Name = p.ProductName,
                    Sku = p.Sku,
                    Barcode = p.Barcode,
                    Unit = p.Unit,
                    CategoryId = p.CategoryId,
                    CategoryName = p.Category != null ? p.Category.CategoryName : "Khác",
                    Price = p.SellingPrice,
                    ImportPrice = p.ImportPrice,
                    Stock = p.StockQuantity,
                    MinStock = p.MinStockLevel,
                    ImageUrl = p.ImageUrl,
                    Status = p.Status,
                    CreatedAt = p.CreatedAt
                })
                .ToListAsync();

            return Ok(ApiResponse<object>.SuccessResult(new
            {
                totalItems = products.Count,
                items = products
            }, "Lấy danh sách sản phẩm thành công!"));
        }

        /// <summary>
        /// ST-2.01.2 & ST-2.01.3: Thêm sản phẩm mới + Upload ảnh + Validation (Chỉ Admin và Thủ kho/Manager)
        /// </summary>
        [HttpPost]
        [Authorize(Roles = "Admin,Manager")]
        public async Task<IActionResult> CreateProduct([FromForm] CreateRequest dto)
        {
            if (!ModelState.IsValid)
            {
                var validationErrors = ModelState
                    .Where(x => x.Value?.Errors.Count > 0)
                    .Select(x => new
                    {
                        field = x.Key,
                        message = x.Value?.Errors.FirstOrDefault()?.ErrorMessage
                    });

                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Dữ liệu nhập vào không hợp lệ!",
                    validationErrors,
                    400
                ));
            }

            var normalizedSku = dto.Sku.Trim();
            var normalizedBarcode = string.IsNullOrWhiteSpace(dto.Barcode)
                ? null
                : dto.Barcode.Trim().ToUpperInvariant();

            // Kiểm tra trùng Mã SKU (dùng normalizedSku đã trim)
            var isSkuExists = await _context.Products.AnyAsync(p => p.Sku == normalizedSku);
            if (isSkuExists)
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    $"Mã SKU '{normalizedSku}' đã tồn tại trong hệ thống!", null, 400
                ));
            }

            // Kiểm tra định dạng và trùng lặp Mã vạch (chỉ kiểm tra khi người dùng có nhập)
            if (normalizedBarcode != null)
            {
                if (!Regex.IsMatch(normalizedBarcode, @"^[A-Z0-9\-_]+$"))
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        "Mã vạch chỉ chấp nhận chữ cái không dấu, số, dấu gạch ngang (-) và gạch dưới (_)!", null, 400
                    ));
                }

                var isBarcodeExists = await _context.Products.AnyAsync(p => p.Barcode == normalizedBarcode);
                if (isBarcodeExists)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Mã vạch '{normalizedBarcode}' đã tồn tại trong hệ thống!", null, 400
                    ));
                }
            }

            // Kiểm tra tồn tại Danh mục
            var categoryExists = await _context.Categories.AnyAsync(c => c.CategoryId == dto.CategoryId);
            if (!categoryExists)
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    $"Danh mục với ID = {dto.CategoryId} không tồn tại trong hệ thống!", null, 400
                ));
            }

            // Xử lý Upload file ảnh vào wwwroot/uploads/products
            string? imageUrl = null;
            if (dto.ImageFile != null && dto.ImageFile.Length > 0)
            {
                var uploadsFolder = Path.Combine(_env.WebRootPath ?? Path.Combine(Directory.GetCurrentDirectory(), "wwwroot"), "uploads", "products");
                if (!Directory.Exists(uploadsFolder))
                {
                    Directory.CreateDirectory(uploadsFolder);
                }

                var uniqueFileName = $"{Guid.NewGuid()}_{Path.GetFileName(dto.ImageFile.FileName)}";
                var filePath = Path.Combine(uploadsFolder, uniqueFileName);

                using (var fileStream = new FileStream(filePath, FileMode.Create))
                {
                    await dto.ImageFile.CopyToAsync(fileStream);
                }

                imageUrl = $"/uploads/products/{uniqueFileName}";
            }

            var product = new Product
            {
                CategoryId = dto.CategoryId,
                ProductName = dto.ProductName.Trim(),
                Sku = normalizedSku,
                Barcode = normalizedBarcode,
                Unit = dto.Unit,
                ImportPrice = dto.ImportPrice,
                SellingPrice = dto.SellingPrice,
                StockQuantity = dto.StockQuantity,
                MinStockLevel = dto.MinStockLevel,
                IsLowStockWarning = dto.StockQuantity <= dto.MinStockLevel,
                ImageUrl = imageUrl,
                CreatedAt = DateTime.UtcNow,
                UpdatedAt = DateTime.UtcNow,
                Status = true
            };

            _context.Products.Add(product);
            await _context.SaveChangesAsync();

            var categoryName = await _context.Categories
                .Where(c => c.CategoryId == dto.CategoryId)
                .Select(c => c.CategoryName)
                .FirstOrDefaultAsync() ?? "Khác";

            var resultDto = new ProductResponse
            {
                Id = product.ProductId,
                Name = product.ProductName,
                Sku = product.Sku,
                Barcode = product.Barcode,
                Unit = product.Unit,
                CategoryId = product.CategoryId,
                CategoryName = categoryName,
                Price = product.SellingPrice,
                ImportPrice = product.ImportPrice,
                Stock = product.StockQuantity,
                MinStock = product.MinStockLevel,
                ImageUrl = product.ImageUrl,
                Status = product.Status,
                CreatedAt = product.CreatedAt
            };

            return StatusCode(201, ApiResponse<ProductResponse>.SuccessResult(
                resultDto,
                "Thêm sản phẩm mới thành công!",
                201
            ));
        }
        /// <summary>
        /// ST-2.02.1: Kiểm tra trùng lặp mã vạch (Barcode) ngay khi quét
        /// </summary>
        [HttpGet("check-barcode")]
        public async Task<IActionResult> CheckBarcode([FromQuery] string barcode)
        {
            if (string.IsNullOrWhiteSpace(barcode))
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Mã vạch không được để trống!", null, 400
                ));
            }

            var normalizedBarcode = barcode.Trim();
            var existingProduct = await _context.Products
                .AsNoTracking()
                .FirstOrDefaultAsync(p => p.Barcode == normalizedBarcode);

            if (existingProduct != null)
            {
                return Ok(ApiResponse<object>.SuccessResult(
                    new { exists = true, productName = existingProduct.ProductName },
                    $"Mã vạch này đã thuộc về sản phẩm '{existingProduct.ProductName}'!"
                ));
            }

            return Ok(ApiResponse<object>.SuccessResult(
                new { exists = false },
                "Mã vạch hợp lệ!"
            ));
        }

        /// <summary>
        /// ST-2.03.1, ST-2.03.2 & ST-2.03.3: Cập nhật mức tồn kho tối thiểu (min_stock) và tự động cập nhật trạng thái cảnh báo
        /// </summary>
        [HttpPut("{id:int}/min-stock")]
        [Authorize(Roles = "Admin,Manager")]
        public async Task<IActionResult> UpdateMinStock(int id, [FromBody] UpdateMinStockRequest? dto)
        {
            if (dto == null || !ModelState.IsValid)
            {
                var validationErrors = ModelState
                    .Where(x => x.Value?.Errors.Count > 0)
                    .Select(x => new
                    {
                        field = x.Key,
                        message = x.Value?.Errors.FirstOrDefault()?.ErrorMessage
                    });

                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Dữ liệu tồn kho tối thiểu không hợp lệ! Vui lòng nhập số nguyên >= 0.",
                    validationErrors,
                    400
                ));
            }

            if (!dto.MinStock.HasValue || dto.MinStock.Value < 0)
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Mức tồn kho tối thiểu phải là số nguyên không âm (>= 0)!",
                    null,
                    400
                ));
            }

            var product = await _context.Products
                .Include(p => p.Category)
                .FirstOrDefaultAsync(p => p.ProductId == id);

            if (product == null)
            {
                return NotFound(ApiResponse<object>.ErrorResult(
                    $"Không tìm thấy sản phẩm với ID = {id}!",
                    null,
                    404
                ));
            }

            product.MinStockLevel = dto.MinStock.Value;
            product.IsLowStockWarning = product.StockQuantity <= product.MinStockLevel;
            product.UpdatedAt = DateTime.UtcNow;

            await _context.SaveChangesAsync();

            var resultDto = new ProductResponse
            {
                Id = product.ProductId,
                Name = product.ProductName,
                Sku = product.Sku,
                Barcode = product.Barcode,
                Unit = product.Unit ?? string.Empty,
                CategoryId = product.CategoryId,
                CategoryName = product.Category?.CategoryName ?? "Khác",
                Price = product.SellingPrice,
                ImportPrice = product.ImportPrice,
                Stock = product.StockQuantity,
                MinStock = product.MinStockLevel,
                ImageUrl = product.ImageUrl,
                Status = product.Status,
                CreatedAt = product.CreatedAt
            };

            return Ok(ApiResponse<ProductResponse>.SuccessResult(
                resultDto,
                "Cập nhật mức tồn kho tối thiểu thành công!"
            ));
        }

        [HttpGet("by-barcode")]
        public async Task<IActionResult> GetProductByBarcode([FromQuery] string code)
        {
            if (string.IsNullOrWhiteSpace(code))
            {
                return BadRequest(new { message = "Mã vạch không được để trống." });
            }

            var normalizedCode = code.Trim();

            var product = await _context.Products
                .AsNoTracking()
                .Where(p => (p.Barcode != null && p.Barcode == normalizedCode) || p.Sku == normalizedCode)
                .Select(p => new
                {
                    id = p.ProductId,
                    name = p.ProductName ?? "",
                    sku = p.Sku ?? "",
                    barcode = p.Barcode,
                    categoryName = p.Category != null ? p.Category.CategoryName : "Chưa phân loại",
                    unit = p.Unit ?? "Cái",
                    importPrice = (decimal?)p.ImportPrice ?? 0m,
                    sellingPrice = (decimal?)p.SellingPrice ?? 0m,
                    stock = (int?)p.StockQuantity ?? 0,
                    minStockLevel = (int?)p.MinStockLevel ?? 0,
                    imageUrl = p.ImageUrl,
                    status = p.Status,
                    isWarning = ((int?)p.StockQuantity ?? 0) <= ((int?)p.MinStockLevel ?? 0)
                })
                .FirstOrDefaultAsync();

            if (product == null)
            {
                return NotFound(new { message = $"Không tìm thấy sản phẩm với mã: {normalizedCode}" });
            }
            if (!product.status)
            {
                return BadRequest(new
                {
                    errorCode = "INACTIVE_PRODUCT",
                    message = $"Sản phẩm '{product.name}' đã ngừng kinh doanh (Status: {product.status})!"
                });
            }
            return Ok(product);
        }


        
        [HttpGet("{id}")]
        public async Task<IActionResult> GetProductById(int id)
        {
            var product = await _context.Products
                .AsNoTracking()
                .Where(p => p.ProductId == id)
                .Select(p => new
                {
                    id = p.ProductId,
                    name = p.ProductName ?? "",
                    sku = p.Sku ?? "",
                    barcode = p.Barcode,
                    categoryName = p.Category != null ? p.Category.CategoryName : "Chưa phân loại",
                    unit = p.Unit ?? "Cái",
                    importPrice = (decimal?)p.ImportPrice ?? 0m,
                    sellingPrice = (decimal?)p.SellingPrice ?? 0m,
                    stock = (int?)p.StockQuantity ?? 0,
                    minStockLevel = (int?)p.MinStockLevel ?? 0,
                    imageUrl = p.ImageUrl,
                    isWarning = ((int?)p.StockQuantity ?? 0) <= ((int?)p.MinStockLevel ?? 0)
                })
                .FirstOrDefaultAsync();

            if (product == null)
            {
                return NotFound(new { message = "Không tìm thấy sản phẩm." });
            }

            return Ok(product);
        }
    }


}