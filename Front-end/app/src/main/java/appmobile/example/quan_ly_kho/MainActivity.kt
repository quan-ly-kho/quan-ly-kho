package appmobile.example.quan_ly_kho

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast

import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel

import appmobile.example.quan_ly_kho.data.local.SessionManager
import appmobile.example.quan_ly_kho.data.model.UserRole
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import appmobile.example.quan_ly_kho.service.MyFirebaseMessagingService
import appmobile.example.quan_ly_kho.ui.features.auth.LoginScreen
import appmobile.example.quan_ly_kho.ui.features.auth.LoginViewModel
import appmobile.example.quan_ly_kho.ui.features.product.AddProductScreen
import appmobile.example.quan_ly_kho.ui.features.product.EditProductScreen
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateInboundReceiptScreen
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptViewModel
import appmobile.example.quan_ly_kho.ui.navigation.MainNavigation
import appmobile.example.quan_ly_kho.ui.theme.Quan_ly_khoTheme
import com.google.firebase.messaging.FirebaseMessaging
import appmobile.example.quan_ly_kho.data.model.UpdateFcmTokenRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingProductIdState = mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ST-1.02.3: Khởi tạo SessionManager đồng thời giải mã JWT token kiểm tra hạn và lấy vai trò
        SessionManager.init(this)
        extractProductIdFromIntent(intent)
        enableEdgeToEdge()

        setContent {
            Quan_ly_khoTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Xin quyền hiển thị thông báo trên Android 13+ (API 33+)
                    val notificationPermissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        Log.d("FCM_PERM", "Quyền thông báo: $isGranted")
                    }

                    LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }

                    // Lắng nghe trạng thái đăng nhập trực tiếp từ StateFlow của SessionManager
                    val isLoggedIn by SessionManager.isLoggedIn.collectAsState()

                    var userName by remember {
                        mutableStateOf(SessionManager.userName ?: "")
                    }

                    var userRole by remember {
                        mutableStateOf(SessionManager.userRole ?: "")
                    }

                    var jwtToken by remember {
                        mutableStateOf(SessionManager.token ?: "")
                    }

                    // State quản lý màn hình & tab đang chọn
                    var currentScreen by rememberSaveable { mutableStateOf("main") }
                    var selectedTab by rememberSaveable { mutableStateOf("home") }
                    var selectedProductForEdit by remember { mutableStateOf<ProductResponse?>(null) }
                    val deepLinkProductId by pendingProductIdState

                    val loginViewModel: LoginViewModel = viewModel()

                    // ST-1.02.3: Khi khởi chạy ứng dụng, nếu đã có token thì gọi API GET /api/v1/auth/me
                    // để xác thực lại và lấy vai trò mới nhất của người dùng từ máy chủ
                    LaunchedEffect(isLoggedIn, jwtToken) {
                        if (isLoggedIn && jwtToken.isNotBlank()) {
                            // ST-4.03.5: Đồng bộ FCM Token
                            syncFcmTokenToServer()

                            try {
                                val response = RetrofitClient.apiService.getCurrentUser("Bearer $jwtToken")
                                if (response.isSuccessful && response.body() != null) {
                                    val userInfo = response.body()!!
                                    userName = userInfo.fullName
                                    userRole = userInfo.role
                                    SessionManager.updateUserInfo(userInfo)
                                    Log.d("AUTH_ME", "Lấy vai trò từ GET /api/v1/auth/me thành công: ${userInfo.role}")
                                } else if (response.code() == 401 || response.code() == 403) {
                                    Log.w("AUTH_ME", "Token hết hạn hoặc tài khoản bị khóa")
                                    SessionManager.clear()
                                    Toast.makeText(
                                        applicationContext,
                                        "Phiên đăng nhập đã hết hạn hoặc tài khoản bị khóa!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            } catch (e: Exception) {
                                Log.e("AUTH_ME", "Lỗi kết nối khi gọi /api/v1/auth/me: ${e.message}")
                            }
                        }
                    }

                    // Hàm tiện ích hiển thị Toast khi cố truy cập luồng chưa phân quyền (ST-1.02.5)
                    val showUnauthorizedToast = {
                        Toast.makeText(
                            applicationContext,
                            "Bạn không có quyền truy cập tính năng này",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    if (!isLoggedIn) {
                        LoginScreen(
                            viewModel = loginViewModel,
                            onLoginSuccess = { authResponse ->
                                SessionManager.saveAuth(authResponse)

                                userName = authResponse.fullName
                                userRole = authResponse.role
                                jwtToken = authResponse.token

                                // Đã sửa lỗi cú pháp ngắt dòng chuỗi ở đây
                                Log.d("LOGIN_SUCCESS", "Xin chào $userName - Quyền: $userRole")

                                Toast.makeText(
                                    applicationContext,
                                    "Đăng nhập thành công! Xin chào $userName",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    } else {
                        val outboundViewModel: CreateOutboundReceiptViewModel = viewModel()
                        when (currentScreen) {
                            "main" -> {
                                MainNavigation(
                                    userName = userName,
                                    userRole = userRole,
                                    jwtToken = jwtToken,
                                    selectedTab = selectedTab,
                                    deepLinkProductId = deepLinkProductId,
                                    onDeepLinkConsumed = {
                                        pendingProductIdState.value = null
                                    },
                                    onTabSelected = { newTab ->
                                        selectedTab = newTab
                                    },
                                    onAddProductClick = {
                                        // ST-1.02.4 & ST-1.02.5: Kiểm tra quyền thêm sản phẩm
                                        if (UserRole.canAddProduct(userRole)) {
                                            currentScreen = "add_product"
                                        } else {
                                            showUnauthorizedToast()
                                        }
                                    },
                                    onProductClick = { product ->
                                        if (UserRole.canAddProduct(userRole)) {
                                            selectedProductForEdit = product
                                            currentScreen = "edit_product"
                                        } else {
                                            showUnauthorizedToast()
                                        }
                                    },
                                    onCreateInboundClick = {
                                        // ST-3.01.5: Kiểm tra quyền tạo phiếu nhập kho (Admin, Manager)
                                        if (UserRole.canImportWarehouse(userRole)) {
                                            currentScreen = "create_inbound_receipt"
                                        } else {
                                            showUnauthorizedToast()
                                        }
                                    },
                                    onResetOutboundForm = {
                                        outboundViewModel.resetForm()
                                    },
                                    onUnauthorizedAccess = {
                                        showUnauthorizedToast()
                                    },
                                    onLogout = {
                                        SessionManager.clear()
                                        loginViewModel.resetState()
                                        userName = ""
                                        userRole = ""
                                        jwtToken = ""
                                        selectedTab = "home"
                                        currentScreen = "main"
                                        selectedProductForEdit = null

                                        Toast.makeText(
                                            applicationContext,
                                            "Đã đăng xuất tài khoản",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            }
                            "create_inbound_receipt" -> {
                                if (!UserRole.canImportWarehouse(userRole)) {
                                    showUnauthorizedToast()
                                    currentScreen = "main"
                                } else {
                                    CreateInboundReceiptScreen(
                                        onBackClick = {
                                            selectedTab = "transactions"
                                            currentScreen = "main"
                                        },
                                        onCreateSuccess = {
                                            selectedTab = "transactions"
                                            currentScreen = "main"
                                        }
                                    )
                                }
                            }
                            "edit_product" -> {
                                val targetProduct = selectedProductForEdit
                                if (!UserRole.canAddProduct(userRole) || targetProduct == null) {
                                    if (!UserRole.canAddProduct(userRole)) showUnauthorizedToast()
                                    currentScreen = "main"
                                } else {
                                    EditProductScreen(
                                        initialProduct = targetProduct,
                                        onBackClick = {
                                            selectedTab = "products"
                                            currentScreen = "main"
                                        },
                                        onProductUpdated = { updated ->
                                            selectedProductForEdit = updated
                                        }
                                    )
                                }
                            }
                            "add_product" -> {
                                if (!UserRole.canAddProduct(userRole)) {
                                    // ST-1.02.5: Chặn nếu không đủ quyền & hiển thị Toast
                                    showUnauthorizedToast()
                                    currentScreen = "main"
                                } else {
                                    AddProductScreen(
                                        onBackClick = {
                                            selectedTab = "products"
                                            currentScreen = "main"
                                        },
                                        onSaveSuccess = {
                                            selectedTab = "products"
                                            currentScreen = "main"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractProductIdFromIntent(intent)
    }

    private fun extractProductIdFromIntent(intent: Intent?) {
        val extras = intent?.extras ?: return
        val key1 = MyFirebaseMessagingService.EXTRA_PRODUCT_ID
        val key2 = "product_id"

        val parsedId = when {
            extras.containsKey(key1) -> {
                extras.getInt(key1, 0).takeIf { it > 0 }
                    ?: extras.getString(key1)?.toIntOrNull()
            }
            extras.containsKey(key2) -> {
                extras.getInt(key2, 0).takeIf { it > 0 }
                    ?: extras.getString(key2)?.toIntOrNull()
            }
            else -> null
        }

        if (parsedId != null && parsedId > 0) {
            Log.d("FCM_NAV", "Nhận productId từ Push Notification: $parsedId")
            pendingProductIdState.value = parsedId
        }
    }

    private fun syncFcmTokenToServer() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w("FCM_TOKEN", "Không lấy được FCM Token", task.exception)
                return@addOnCompleteListener
            }
            val token = task.result ?: return@addOnCompleteListener
            Log.d("FCM_TOKEN", "FCM Token hiện tại: $token")
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val res = RetrofitClient.apiService.updateFcmToken(UpdateFcmTokenRequest(token))
                    if (res.isSuccessful) {
                        Log.d("FCM_TOKEN", "Đã đồng bộ FCM Token lên Backend thành công!")
                    } else {
                        Log.w("FCM_TOKEN", "Backend từ chối lưu token: HTTP ${res.code()}")
                    }
                } catch (e: Exception) {
                    Log.e("FCM_TOKEN", "Lỗi mạng khi gửi FCM Token: ${e.message}")
                }
            }
        }
    }
}