using System;
using System.Collections.Generic;
using System.Linq;
using System.Security.Claims;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.InventoryReceipt;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.Models;
using SupermarketAPI.Services;

namespace SupermarketAPI.Controllers.InventoryReceipts
{
    [ApiController]
    [Route("api/v1/inventory-receipts")]
    [Authorize]
    public class InventoryReceiptsController : ControllerBase
    {
        private readonly MegaMartInventoryDbContext _context;
        private readonly IReceiptCodeGeneratorService _codeGenerator;
        private readonly IFcmNotificationService? _fcmService;

        public InventoryReceiptsController(
            MegaMartInventoryDbContext context,
            IReceiptCodeGeneratorService codeGenerator,
            IFcmNotificationService? fcmService = null)
        {
            _context = context;
            _codeGenerator = codeGenerator;
            _fcmService = fcmService;
        }
        public class RejectReceiptRequest
        {
            public string RejectionReason { get; set; } = string.Empty;
        }
        /// <summary>
        /// ST-3.01.4: Tạo phiếu nhập/xuất kho ở trạng thái PENDING (Chờ duyệt), chưa tác động tồn kho thực tế.
        /// </summary>
        /// 

        // 1. Lấy danh sách phiếu nhập/xuất (mới nhất lên đầu)
        [HttpGet]
        [Authorize]
        public async Task<IActionResult> GetReceipts(
      [FromQuery] string? receiptType,
      [FromQuery] string? status,
      [FromQuery] int? createdBy,
      [FromQuery] string? search)
        {
            var query = _context.InventoryReceipts
                .AsNoTracking()
                .AsQueryable();

            if (!string.IsNullOrWhiteSpace(receiptType) && !receiptType.Equals("ALL", StringComparison.OrdinalIgnoreCase))
            {
                var type = receiptType.Trim().ToUpperInvariant();
                query = query.Where(r => r.ReceiptType == type);
            }

            if (!string.IsNullOrWhiteSpace(status) && !status.Equals("ALL", StringComparison.OrdinalIgnoreCase))
            {
                var st = status.Trim().ToUpperInvariant();
                query = query.Where(r => r.Status == st);
            }

            if (createdBy.HasValue && createdBy.Value > 0)
            {
                query = query.Where(r => r.CreatedBy == createdBy.Value);
            }

            if (!string.IsNullOrWhiteSpace(search))
            {
                var kw = search.Trim();
                query = query.Where(r =>
                    r.ReceiptCode.Contains(kw) ||
                    (r.Note != null && r.Note.Contains(kw)) ||
                    (r.CreatedByNavigation != null && r.CreatedByNavigation.FullName.Contains(kw))
                );
            }

            var receipts = await query
                .OrderByDescending(r => r.CreatedAt)
                .Select(r => new
                {
                    id = r.Id,
                    receiptCode = r.ReceiptCode,
                    receiptType = r.ReceiptType,
                    status = r.Status,
                    destinationLocation = r.DestinationLocation,
                    supplierName = r.Supplier != null ? r.Supplier.SupplierName : null,
                    note = r.Note,
                    rejectionReason = r.RejectionReason,
                    totalItems = r.TotalItems,
                    totalQuantity = r.TotalQuantity,
                    createdBy = r.CreatedBy,
                    createdByName = r.CreatedByNavigation != null
                        ? $"{r.CreatedByNavigation.FullName} ({r.CreatedByNavigation.Role})"
                        : $"User #{r.CreatedBy}",
                    createdAt = r.CreatedAt
                })
                .ToListAsync();

            return Ok(ApiResponse<object>.SuccessResult(receipts, "Lấy danh sách phiếu thành công!", 200));
        }

        // 2. Duyệt phiếu (để khi bấm "✔ Duyệt phiếu" trên app cũng lưu xuống DB luôn)
        [HttpPatch("{id:long}/approve")]
        [Authorize]
        // PUT: api/v1/receipts/{id}/approve
        [HttpPut("{id:long}/approve")]
        [Authorize(Roles = "ADMIN,MANAGER,Admin,Manager,Quản lý")] // ST-3.04.4: Chỉ Quản lý được phép duyệt
        public async Task<IActionResult> ApproveReceipt(long id)
        {
            var userIdClaim = User.FindFirst(ClaimTypes.NameIdentifier)?.Value
                           ?? User.FindFirst("userId")?.Value;
            if (!int.TryParse(userIdClaim, out int managerId) || managerId <= 0)
            {
                return Unauthorized(ApiResponse<object>.ErrorResult("Không xác định được tài khoản Quản lý!", null, 401));
            }

            // ST-3.04.2: Sử dụng DB Transaction đảm bảo toàn vẹn dữ liệu tồn kho
            await using var transaction = await _context.Database.BeginTransactionAsync();
            try
            {
                var receipt = await _context.InventoryReceipts
                    .Include(r => r.ReceiptDetails)
                    .FirstOrDefaultAsync(r => r.Id == id);

                if (receipt == null)
                {
                    return NotFound(ApiResponse<object>.ErrorResult("Không tìm thấy phiếu kho!", null, 404));
                }

                if (!string.Equals(receipt.Status, "PENDING", StringComparison.OrdinalIgnoreCase))
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Phiếu đang ở trạng thái '{receipt.Status}', không thể duyệt lại!", null, 400));
                }

                var productIds = receipt.ReceiptDetails.Select(d => d.ProductId).Distinct().ToList();
                var products = await _context.Products
                    .Where(p => productIds.Contains(p.ProductId))
                    .ToDictionaryAsync(p => p.ProductId);

                bool isOutbound = string.Equals(receipt.ReceiptType, "OUTBOUND", StringComparison.OrdinalIgnoreCase);

                foreach (var detail in receipt.ReceiptDetails)
                {
                    if (!products.TryGetValue(detail.ProductId, out var prod))
                    {
                        await transaction.RollbackAsync();
                        return BadRequest(ApiResponse<object>.ErrorResult(
                            $"Sản phẩm '{detail.ProductName}' (ID: {detail.ProductId}) không còn tồn tại!", null, 400));
                    }

                    if (isOutbound)
                    {
                        if (prod.StockQuantity < detail.Quantity)
                        {
                            await transaction.RollbackAsync();
                            return BadRequest(ApiResponse<object>.ErrorResult(
                                $"Không đủ tồn kho để xuất '{prod.ProductName}' (Tồn hiện tại: {prod.StockQuantity}, Yêu cầu: {detail.Quantity})!",
                                null, 400));
                        }
                        prod.StockQuantity -= detail.Quantity;
                    }
                    else
                    {
                        prod.StockQuantity += detail.Quantity;
                    }
                }

                var now = DateTime.Now;
                receipt.Status = "APPROVED";
                receipt.ApprovedBy = managerId;
                receipt.ApprovedAt = now;
                receipt.UpdatedAt = now;

                await _context.SaveChangesAsync();

                // ST-4.03.3: Kiểm tra hàng cận tồn tối thiểu sau khi duyệt phiếu xuất và gửi FCM cho Quản lý
                if (isOutbound)
                {
                    var lowStockProducts = products.Values
                        .Where(p => p.StockQuantity <= p.MinStockLevel)
                        .ToList();

                    if (lowStockProducts.Count > 0)
                    {
                        var managerTokens = await _context.Users
                            .AsNoTracking()
                            .Where(u => u.Status
                                     && !string.IsNullOrEmpty(u.FcmToken)
                                     && (u.Role == "Admin"))
                            .Select(u => u.FcmToken!)
                            .ToListAsync();

                        if (managerTokens.Count > 0 && _fcmService != null)
                        {
                            foreach (var p in lowStockProducts)
                            {
                                await _fcmService.SendLowStockAlertAsync(
                                    managerTokens,
                                    p.ProductId,
                                    p.ProductName,
                                    p.Sku,
                                    p.StockQuantity,
                                    p.MinStockLevel
                                );
                            }
                        }
                    }
                }

                await transaction.CommitAsync();

                return Ok(ApiResponse<object>.SuccessResult(null, $"Đã duyệt phiếu {receipt.ReceiptCode} và cập nhật tồn kho!", 200));
            }
            catch (Exception ex)
            {
                await transaction.RollbackAsync();
                return StatusCode(500, ApiResponse<object>.ErrorResult($"Lỗi hệ thống khi duyệt phiếu: {ex.Message}", null, 500));
            }
        }

        [HttpGet("next-code")]
        public async Task<IActionResult> GetNextReceiptCode([FromQuery] string receiptType)
        {
            var normalizedType = receiptType?.Trim().ToUpperInvariant();
            if (normalizedType != "INBOUND" && normalizedType != "OUTBOUND")
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Loại phiếu không hợp lệ! Chỉ chấp nhận INBOUND hoặc OUTBOUND.", null, 400
                ));
            }

            var receiptCode = await _codeGenerator.GenerateReceiptCodeAsync(normalizedType, DateTime.Now);
            return Ok(ApiResponse<string>.SuccessResult(receiptCode, "Lấy mã phiếu tiếp theo thành công!"));
        }

        [HttpPost]
        public async Task<IActionResult> CreateReceipt([FromBody] CreateInventoryReceiptRequest dto)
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

            var userIdClaim = User?.FindFirst(ClaimTypes.NameIdentifier)?.Value
                           ?? User?.FindFirst("nameid")?.Value
                           ?? User?.FindFirst("sub")?.Value;

            if (string.IsNullOrEmpty(userIdClaim) || !int.TryParse(userIdClaim, out int currentUserId))
            {
                return Unauthorized(ApiResponse<object>.ErrorResult(
                    "Token không hợp lệ hoặc không xác định được người tạo phiếu!", null, 401
                ));
            }

            var userExists = await _context.Users.AnyAsync(u => u.UserId == currentUserId && u.Status);
            if (!userExists)
            {
                return Unauthorized(ApiResponse<object>.ErrorResult(
                    "Tài khoản người tạo không tồn tại hoặc đã bị khóa!", null, 401
                ));
            }

            var receiptType = dto.ReceiptType.Trim().ToUpperInvariant();
            if (receiptType != "INBOUND" && receiptType != "OUTBOUND")
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Loại phiếu không hợp lệ! Chỉ chấp nhận INBOUND hoặc OUTBOUND.", null, 400
                ));
            }

            string? supplierName = null;
            if (receiptType == "INBOUND")
            {
                if (!dto.SupplierId.HasValue || dto.SupplierId.Value <= 0)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        "Vui lòng chọn nhà cung cấp cho phiếu nhập kho!", null, 400
                    ));
                }

                var supplier = await _context.Suppliers
                    .AsNoTracking()
                    .FirstOrDefaultAsync(s => s.SupplierId == dto.SupplierId.Value);

                if (supplier == null)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Nhà cung cấp với ID {dto.SupplierId.Value} không tồn tại!", null, 400
                    ));
                }

                supplierName = supplier.SupplierName;
            }
            else if (dto.SupplierId.HasValue && dto.SupplierId.Value > 0)
            {
                var supplier = await _context.Suppliers
                    .AsNoTracking()
                    .FirstOrDefaultAsync(s => s.SupplierId == dto.SupplierId.Value);

                if (supplier == null)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Nhà cung cấp với ID {dto.SupplierId.Value} không tồn tại!", null, 400
                    ));
                }

                supplierName = supplier.SupplierName;
            }

            // ---> BẮT ĐẦU DÁN TỪ ĐÂY (Thay thế từ dòng "var detailEntities = ..." đến hết vòng "foreach")
            if (dto.Details == null || dto.Details.Count == 0)
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Danh sách sản phẩm trong phiếu không được trống!", null, 400
                ));
            }

            // Gom nhóm cộng dồn các dòng trùng sản phẩm
            var normalizedDetails = dto.Details
                .GroupBy(d => d.ProductId > 0 ? $"ID:{d.ProductId}" : $"SKU:{d.Sku?.Trim().ToUpperInvariant()}")
                .Select(g => new
                {
                    ProductId = g.First().ProductId,
                    Sku = g.First().Sku,
                    Quantity = g.Sum(x => x.Quantity),
                    UnitPrice = g.Last().UnitPrice,
                    ExpiryDate = g.Last().ExpiryDate
                })
                .ToList();

            var detailEntities = new List<ReceiptDetail>();
            foreach (var item in normalizedDetails)
            {
                if (item.Quantity <= 0)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Số lượng sản phẩm (ID: {item.ProductId}, SKU: '{item.Sku}') phải lớn hơn 0!",
                        null,
                        400
                    ));
                }

                Models.Product? product = null;

                if (item.ProductId > 0)
                {
                    product = await _context.Products
                        .AsNoTracking()
                        .FirstOrDefaultAsync(p => p.ProductId == item.ProductId && p.Status);
                }
                else if (!string.IsNullOrWhiteSpace(item.Sku))
                {
                    var normalizedSku = item.Sku.Trim();
                    product = await _context.Products
                        .AsNoTracking()
                        .FirstOrDefaultAsync(p => p.Sku == normalizedSku && p.Status);
                }

                if (product == null)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm (ID: {item.ProductId}, SKU: '{item.Sku}') không tồn tại hoặc đã ngừng kinh doanh!",
                        null,
                        400
                    ));
                }

                if (receiptType == "OUTBOUND" && item.Quantity > product.StockQuantity)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm '{product.ProductName}' (SKU: {product.Sku}) chỉ còn {product.StockQuantity} trong kho, không đủ để xuất {item.Quantity}!",
                        null,
                        400
                    ));
                }

                var unitPrice = item.UnitPrice ??
                    (receiptType == "INBOUND" ? product.ImportPrice : product.SellingPrice);
                if (receiptType == "INBOUND" && unitPrice <= 0)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Đơn giá nhập của sản phẩm '{product.ProductName}' phải lớn hơn 0!", null, 400
                    ));
                }

                detailEntities.Add(new ReceiptDetail
                {
                    ProductId = product.ProductId,
                    Sku = product.Sku,
                    ProductName = product.ProductName,
                    Quantity = item.Quantity,
                    UnitPrice = unitPrice,
                    ExpiryDate = item.ExpiryDate,
                    AvailableStock = product.StockQuantity
                });
            }

            var now = DateTime.Now;
            var receiptCode = await _codeGenerator.GenerateReceiptCodeAsync(receiptType, now);

            var receipt = new InventoryReceipt
            {
                ReceiptCode = receiptCode,
                ReceiptType = receiptType,
                Status = "PENDING",
                SupplierId = dto.SupplierId,
                DestinationLocation = string.IsNullOrWhiteSpace(dto.DestinationLocation) ? null : dto.DestinationLocation.Trim(),
                CreatedBy = currentUserId,
                Note = string.IsNullOrWhiteSpace(dto.Note) ? null : dto.Note.Trim(),
                TotalItems = detailEntities.Count,
                TotalQuantity = detailEntities.Sum(d => d.Quantity),
                CreatedAt = now,
                UpdatedAt = now,
                ReceiptDetails = detailEntities
            };

            _context.InventoryReceipts.Add(receipt);
            await _context.SaveChangesAsync();

            var responseDto = new InventoryReceiptResponse
            {
                Id = receipt.Id,
                ReceiptCode = receipt.ReceiptCode,
                ReceiptType = receipt.ReceiptType,
                Status = receipt.Status,
                SupplierId = receipt.SupplierId,
                SupplierName = supplierName,
                DestinationLocation = receipt.DestinationLocation,
                CreatedBy = receipt.CreatedBy,
                Note = receipt.Note,
                TotalItems = receipt.TotalItems,
                TotalQuantity = receipt.TotalQuantity,
                CreatedAt = receipt.CreatedAt,
                UpdatedAt = receipt.UpdatedAt,
                Details = receipt.ReceiptDetails.Select(d => new ReceiptDetailResponse
                {
                    Id = d.Id,
                    ProductId = d.ProductId,
                    Sku = d.Sku,
                    ProductName = d.ProductName,
                    Quantity = d.Quantity,
                    UnitPrice = d.UnitPrice,
                    ExpiryDate = d.ExpiryDate,
                    AvailableStock = d.AvailableStock
                }).ToList()
            };

            return StatusCode(201, ApiResponse<InventoryReceiptResponse>.SuccessResult(
                responseDto,
                "Tạo phiếu kho ở trạng thái PENDING thành công!",
                201
            ));
        }

        [HttpPost("export")]
        public async Task<IActionResult> CreateExportReceipt([FromBody] CreateExportReceiptRequest request)
        {
            if (!ModelState.IsValid)
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Dữ liệu phiếu xuất không hợp lệ!", ModelState, 400
                ));
            }

            // Gộp số lượng nếu cùng một sản phẩm xuất hiện nhiều dòng
            var groupedItems = request.Items
                .GroupBy(i => i.ProductId)
                .Select(g => new ExportReceiptItemDto
                {
                    ProductId = g.Key,
                    Quantity = g.Sum(x => x.Quantity)
                })
                .ToList();

            // 1. Kiểm tra tồn kho khả dụng (Số lượng xuất <= Số tồn thực tế)
            var productIds = groupedItems.Select(i => i.ProductId).ToList();
            var productsInDb = await _context.Products
                .Where(p => productIds.Contains(p.ProductId))
                .ToDictionaryAsync(p => p.ProductId);

            foreach (var item in groupedItems)
            {
                if (!productsInDb.TryGetValue(item.ProductId, out var product))
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm ID = {item.ProductId} không tồn tại trong hệ thống!", null, 400
                    ));
                }
                // BỔ SUNG: Chặn sản phẩm đã ngừng kinh doanh / không hoạt động (Status != 1)
                if (!product.Status)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm '{product.ProductName}' ({product.Sku}) đã ngừng hoạt động, không thể lập phiếu xuất!",
                        null,
                        400
                    ));
                }

                // BỔ SUNG: Chặn số lượng <= 0
                if (item.Quantity <= 0)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Số lượng xuất của '{product.ProductName}' phải lớn hơn 0!",
                        null,
                        400
                    ));
                }

                if (item.Quantity > product.StockQuantity)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm '{product.ProductName}' vượt quá tồn kho khả dụng (Xuất: {item.Quantity}, Tồn thực tế: {product.StockQuantity})!",
                        null,
                        400
                    ));
                }
            }

            // 2. Lấy UserId nhân viên tạo phiếu từ JWT Token
            var userIdClaim = User.FindFirst(ClaimTypes.NameIdentifier)?.Value
                              ?? User.FindFirst("userId")?.Value;
            int.TryParse(userIdClaim, out int createdByUserId);

            var now = DateTime.UtcNow;

            // 3. Khởi tạo phiếu xuất kho ở trạng thái "Pending" (Chờ duyệt - chưa trừ tồn kho)
            var receipt = new InventoryReceipt
            {
                ReceiptCode = $"PX-{now:yyyyMMddHHmmss}",
                ReceiptType = "OUTBOUND",
                Status = "PENDING",
                SupplierId = null,
                DestinationLocation = request.DestinationArea.Trim(),
                Note = request.Note?.Trim(),
                CreatedBy = createdByUserId > 0 ? createdByUserId : 1,
                TotalItems = groupedItems.Count,
                TotalQuantity = groupedItems.Sum(i => i.Quantity),
                CreatedAt = now,
                UpdatedAt = now,
                ReceiptDetails = groupedItems.Select(item =>
                {
                    var prod = productsInDb[item.ProductId];
                    return new ReceiptDetail
                    {
                        ProductId = item.ProductId,
                        Sku = prod.Sku,
                        ProductName = prod.ProductName,
                        Quantity = item.Quantity,
                        UnitPrice = prod.SellingPrice,
                        AvailableStock = prod.StockQuantity
                    };
                }).ToList()
            };

            _context.InventoryReceipts.Add(receipt);
            await _context.SaveChangesAsync();

            // 4. Map sang InventoryReceiptResponse có sẵn của dự án
            var responseDto = new InventoryReceiptResponse
            {
                Id = receipt.Id,
                ReceiptCode = receipt.ReceiptCode,
                ReceiptType = receipt.ReceiptType,
                Status = receipt.Status,
                SupplierId = receipt.SupplierId,
                DestinationLocation = receipt.DestinationLocation,
                CreatedBy = receipt.CreatedBy,
                Note = receipt.Note,
                TotalItems = groupedItems.Count,
                TotalQuantity = groupedItems.Sum(i => i.Quantity),
                CreatedAt = receipt.CreatedAt,
                UpdatedAt = receipt.UpdatedAt,
                Details = receipt.ReceiptDetails.Select(d =>
                {
                    var prod = productsInDb[d.ProductId];
                    return new ReceiptDetailResponse
                    {
                        Id = d.Id,
                        ProductId = d.ProductId,
                        Sku = prod.Sku,
                        ProductName = prod.ProductName,
                        Quantity = d.Quantity,
                        UnitPrice = d.UnitPrice,
                        AvailableStock = prod.StockQuantity
                    };
                }).ToList()
            };

            return StatusCode(201, ApiResponse<InventoryReceiptResponse>.SuccessResult(
                responseDto,
                "Tạo phiếu xuất kho thành công! Phiếu đang ở trạng thái Chờ duyệt.",
                201
            ));
        }

        // ST-3.04.6: Xem chi tiết phiếu trước khi duyệt
        
        // GET: api/v1/receipts/{id} — Lấy đầy đủ thông tin phiếu và danh sách mặt hàng chờ duyệt
        [HttpGet("{id:long}")]
        [Authorize]
        public async Task<IActionResult> GetReceiptDetail(long id)
        {
            var receipt = await _context.InventoryReceipts
                .AsNoTracking()
                .Where(r => r.Id == id)
                .Select(r => new
                {
                    id = r.Id,
                    receiptCode = r.ReceiptCode,
                    receiptType = r.ReceiptType,
                    status = r.Status,
                    destinationLocation = r.DestinationLocation,
                    supplierName = r.Supplier != null ? r.Supplier.SupplierName : null,
                    note = r.Note,
                    rejectionReason = r.RejectionReason,
                    totalItems = r.TotalItems,
                    totalQuantity = r.TotalQuantity,
                    createdByName = r.CreatedByNavigation != null
                        ? $"{r.CreatedByNavigation.FullName} ({r.CreatedByNavigation.Role})"
                        : $"User #{r.CreatedBy}",
                    approvedByName = r.ApprovedByNavigation != null ? r.ApprovedByNavigation.FullName : null,
                    approvedAt = r.ApprovedAt,
                    createdAt = r.CreatedAt,
                    details = r.ReceiptDetails.Select(d => new
                    {
                        id = d.Id,
                        productId = d.ProductId,
                        sku = d.Sku,
                        productName = d.ProductName,
                        unit = d.Product != null ? d.Product.Unit : "Cái",
                        quantity = d.Quantity,
                        unitPrice = d.UnitPrice,
                        expiryDate = d.ExpiryDate,
                        availableStock = d.Product != null ? d.Product.StockQuantity : d.AvailableStock
                    }).ToList()
                })
                .FirstOrDefaultAsync();

            if (receipt == null)
            {
                return NotFound(ApiResponse<object>.ErrorResult("Không tìm thấy phiếu kho!", null, 404));
            }

            return Ok(ApiResponse<object>.SuccessResult(receipt, "Lấy chi tiết phiếu thành công!", 200));
        }

        // ST-3.04.3: Từ chối phiếu nhập/xuất kho
        // PUT: api/v1/inventory-receipts/{id}/reject
        [HttpPut("{id:long}/reject")]
        [Authorize(Roles = "ADMIN,MANAGER,Admin,Manager,Quản lý")]
        public async Task<IActionResult> RejectReceipt(long id, [FromBody] RejectReceiptRequest request)
        {
            var userIdClaim = User.FindFirst(ClaimTypes.NameIdentifier)?.Value
                           ?? User.FindFirst("userId")?.Value;
            if (!int.TryParse(userIdClaim, out int managerId) || managerId <= 0)
            {
                return Unauthorized(ApiResponse<object>.ErrorResult("Không xác định được tài khoản Quản lý!", null, 401));
            }

            if (string.IsNullOrWhiteSpace(request?.RejectionReason))
            {
                return BadRequest(ApiResponse<object>.ErrorResult("Vui lòng nhập lý do từ chối phiếu!", null, 400));
            }

            var receipt = await _context.InventoryReceipts
                .FirstOrDefaultAsync(r => r.Id == id);

            if (receipt == null)
            {
                return NotFound(ApiResponse<object>.ErrorResult("Không tìm thấy phiếu kho!", null, 404));
            }

            if (!string.Equals(receipt.Status, "PENDING", StringComparison.OrdinalIgnoreCase))
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    $"Phiếu đang ở trạng thái '{receipt.Status}', không thể từ chối!", null, 400));
            }

            var now = DateTime.Now;
            receipt.Status = "REJECTED";
            receipt.RejectionReason = request.RejectionReason.Trim();
            receipt.ApprovedBy = managerId;
            receipt.ApprovedAt = now;
            receipt.UpdatedAt = now;

            await _context.SaveChangesAsync();

            return Ok(ApiResponse<object>.SuccessResult(null, $"Đã từ chối phiếu {receipt.ReceiptCode}!", 200));
        }
    }
}