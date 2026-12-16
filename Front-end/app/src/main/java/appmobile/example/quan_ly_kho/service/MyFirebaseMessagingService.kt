package appmobile.example.quan_ly_kho.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import appmobile.example.quan_ly_kho.MainActivity
import appmobile.example.quan_ly_kho.R
import appmobile.example.quan_ly_kho.data.local.NotificationStateHolder
import appmobile.example.quan_ly_kho.data.local.SessionManager
import appmobile.example.quan_ly_kho.data.model.UpdateFcmTokenRequest
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID = "low_stock_alerts"
        const val CHANNEL_NAME = "Cảnh báo hàng cận tồn"
        const val EXTRA_PRODUCT_ID = "productId"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM_TOKEN", "Token mới được cấp: $token")
        // Nếu người dùng đang đăng nhập thì tự động đồng bộ token mới lên Backend
        if (!SessionManager.token.isNullOrBlank()) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    RetrofitClient.apiService.updateFcmToken(UpdateFcmTokenRequest(token))
                } catch (e: Exception) {
                    Log.e("FCM_TOKEN", "Lỗi cập nhật token mới: ${e.message}")
                }
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Cảnh báo hàng cận tồn tối thiểu!"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Có mặt hàng sắp hết trong kho, vui lòng kiểm tra."

        val productIdStr = message.data["productId"] ?: message.data["product_id"]
        val productId = productIdStr?.toIntOrNull()
        val sku = message.data["sku"]

        // Cập nhật chấm đỏ (Badge) và danh sách thông báo trên Dashboard (ST-4.03.7)
        NotificationStateHolder.addNotification(
            title = title,
            body = body,
            productId = productId,
            sku = sku
        )

        // Hiển thị thông báo lên thanh trạng thái ngay cả khi app đang mở (Foreground)
        showSystemNotification(title, body, productId)
    }

    private fun showSystemNotification(title: String, body: String, productId: Int?) {
        val notificationManager =
            getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo khi tồn kho sản phẩm chạm hoặc thấp hơn mức tối thiểu"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (productId != null && productId > 0) {
                putExtra(EXTRA_PRODUCT_ID, productId)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            productId ?: System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(productId ?: System.currentTimeMillis().toInt(), notification)
    }
}