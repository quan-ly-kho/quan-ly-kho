package appmobile.example.quan_ly_kho.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LowStockNotificationItem(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val body: String,
    val productId: Int?,
    val sku: String?,
    val receivedAt: String = SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date()),
    val isRead: Boolean = false
)

object NotificationStateHolder {
    private val _notifications = MutableStateFlow<List<LowStockNotificationItem>>(emptyList())
    val notifications: StateFlow<List<LowStockNotificationItem>> = _notifications.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    fun addNotification(title: String, body: String, productId: Int?, sku: String?) {
        val newItem = LowStockNotificationItem(
            title = title,
            body = body,
            productId = productId,
            sku = sku,
            isRead = false
        )
        val updated = listOf(newItem) + _notifications.value
        _notifications.value = updated
        _unreadCount.value = updated.count { !it.isRead }
    }

    fun markAllAsRead() {
        val updated = _notifications.value.map { it.copy(isRead = true) }
        _notifications.value = updated
        _unreadCount.value = 0
    }
}