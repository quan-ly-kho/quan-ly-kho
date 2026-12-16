using System.Collections.Generic;
using System.Threading.Tasks;

namespace SupermarketAPI.Services
{
    public interface IFcmNotificationService
    {
        Task SendLowStockAlertAsync(
            IEnumerable<string> fcmTokens,
            int productId,
            string productName,
            string sku,
            int currentQty,
            int minStockLevel
        );
    }
}