using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using FirebaseAdmin;
using FirebaseAdmin.Messaging;
using Google.Apis.Auth.OAuth2;
using Microsoft.AspNetCore.Hosting;
using Microsoft.Extensions.Logging;

namespace SupermarketAPI.Services
{
    public class FcmNotificationService : IFcmNotificationService
    {
        private readonly ILogger<FcmNotificationService> _logger;
        private readonly bool _isInitialized;

        public FcmNotificationService(ILogger<FcmNotificationService> logger, IWebHostEnvironment env)
        {
            _logger = logger;
            var credPath = Path.Combine(env.ContentRootPath, "firebase-adminsdk.json");

            if (FirebaseApp.DefaultInstance == null)
            {
                if (File.Exists(credPath))
                {
                    var credential = CredentialFactory
                        .FromFile<ServiceAccountCredential>(credPath)
                        .ToGoogleCredential();

                    FirebaseApp.Create(new AppOptions
                    {
                        Credential = credential
                    });
                    _isInitialized = true;
                }
                else
                {
                    _logger.LogWarning("Không tìm thấy file firebase-adminsdk.json tại {Path}. Bỏ qua gửi FCM.", credPath);
                    _isInitialized = false;
                }
            }
            else
            {
                _isInitialized = true;
            }
        }

        public async Task SendLowStockAlertAsync(
            IEnumerable<string> fcmTokens,
            int productId,
            string productName,
            string sku,
            int currentQty,
            int minStockLevel)
        {
            var validTokens = fcmTokens
                .Where(t => !string.IsNullOrWhiteSpace(t))
                .Distinct()
                .ToList();

            if (!_isInitialized || validTokens.Count == 0)
                return;

            var messages = validTokens.Select(token => new Message
            {
                Token = token,
                Notification = new Notification
                {
                    Title = "Cảnh báo hàng cận tồn tối thiểu!",
                    Body = $"{productName} ({sku}) chỉ còn {currentQty} (mức tối thiểu: {minStockLevel}). Vui lòng đặt hàng bổ sung."
                },
                Data = new Dictionary<string, string>
                {
                    { "type", "LOW_STOCK_ALERT" },
                    { "productId", productId.ToString() },
                    { "sku", sku }
                },
                Android = new AndroidConfig
                {
                    Priority = Priority.High,
                    Notification = new AndroidNotification
                    {
                        ChannelId = "low_stock_alerts"
                    }
                }
            }).ToList();

            try
            {
                var response = await FirebaseMessaging.DefaultInstance.SendEachAsync(messages);
                _logger.LogInformation("FCM LowStockAlert ({Sku}): Thành công {Success}/{Total}",
                    sku, response.SuccessCount, validTokens.Count);

                for (int i = 0; i < response.Responses.Count; i++)
                {
                    if (!response.Responses[i].IsSuccess)
                    {
                        _logger.LogWarning("FCM lỗi token [{Index}]: {Error}",
                            i, response.Responses[i].Exception?.Message);
                    }
                }
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Lỗi khi gửi FCM thông báo cận tồn cho sản phẩm {ProductId}", productId);
            }
        }
    }
}