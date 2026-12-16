package appmobile.example.quan_ly_kho.ui.features.product

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

sealed interface ContinuousScanStatus {
    object Idle : ContinuousScanStatus
    data class Success(val message: String) : ContinuousScanStatus
    data class Error(val message: String) : ContinuousScanStatus
}

private fun Context.findActivityForContinuousScan(): Activity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) return currentContext
        currentContext = currentContext.baseContext
    }
    return null
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun ContinuousBarcodeScannerDialog(
    title: String = "Quét mã vạch liên tục",
    totalScannedQty: Int,
    scanStatus: ContinuousScanStatus,
    isProcessing: Boolean = false,
    onBarcodeDetected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraProviderFuture = remember(context) { ProcessCameraProvider.getInstance(context) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val activity = remember(context) { context.findActivityForContinuousScan() }

    // Bộ chống quét trùng liên tục cùng 1 mã trong 1.5 giây
    var lastScannedCode by remember { mutableStateOf("") }
    var lastScannedTime by remember { mutableLongStateOf(0L) }
    val currentProcessing by rememberUpdatedState(isProcessing)

    // Âm thanh & Rung phản hồi
    val toneGenerator = remember { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100) }
    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (e: Exception) {
                Log.e("ContinuousScanner", "Lỗi giải phóng Camera", e)
            }
            barcodeScanner.close()
            cameraExecutor.shutdown()
            toneGenerator.release()
        }
    }

    LaunchedEffect(scanStatus) {
        when (scanStatus) {
            is ContinuousScanStatus.Success -> {
                toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                vibrateFeedback(context, isError = false)
            }
            is ContinuousScanStatus.Error -> {
                toneGenerator.startTone(ToneGenerator.TONE_SUP_ERROR, 450)
                vibrateFeedback(context, isError = true)
            }
            ContinuousScanStatus.Idle -> Unit
        }
    }

    val frameColor by animateColorAsState(
        targetValue = when (scanStatus) {
            is ContinuousScanStatus.Success -> Color(0xFF22C55E) // Xanh lá hợp lệ
            is ContinuousScanStatus.Error -> Color(0xFFFF3B30)   // Đỏ cảnh báo lỗi
            ContinuousScanStatus.Idle -> Color.White
        },
        label = "scan_frame_color"
    )

    val redAlertOverlay by animateColorAsState(
        targetValue = if (scanStatus is ContinuousScanStatus.Error) {
            Color(0x55DC2626) // Phủ đỏ màn hình khi mã không hợp lệ
        } else {
            Color.Transparent
        },
        label = "scan_red_overlay"
    )

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    var isPermanentlyDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            val canShowRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA)
            } ?: false
            isPermanentlyDenied = !canShowRationale
        } else {
            isPermanentlyDenied = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasCameraPermission = granted
                if (granted) isPermanentlyDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("continuous_barcode_scanner_dialog")
        ) {
            // 1. VÙNG CAMERA (DUY TRÌ BẬT XUYÊN SUỐT)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.68f)
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null && !currentProcessing) {
                                        val image = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        barcodeScanner.process(image)
                                            .addOnSuccessListener { barcodes ->
                                                val rawCode = barcodes.firstOrNull()?.rawValue?.trim()
                                                if (!rawCode.isNullOrBlank()) {
                                                    val now = System.currentTimeMillis()
                                                    // Chặn quét lặp cùng 1 mã trong 1500ms; mã khác nhận ngay
                                                    if (rawCode != lastScannedCode || (now - lastScannedTime) > 1500L) {
                                                        lastScannedCode = rawCode
                                                        lastScannedTime = now
                                                        onBarcodeDetected(rawCode)
                                                    }
                                                }
                                            }
                                            .addOnFailureListener { e ->
                                                Log.e("ContinuousScanner", "Lỗi đọc Barcode", e)
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    } else {
                                        imageProxy.close()
                                    }
                                }

                                try {
                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageAnalysis
                                    )
                                } catch (e: Exception) {
                                    Log.e("ContinuousScanner", "Không thể mở Camera", e)
                                }
                            }, ContextCompat.getMainExecutor(ctx))

                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Lớp phủ đỏ cảnh báo khi quét trúng mã lỗi/không tồn tại
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(redAlertOverlay)
                    )

                    // Khung ngắm Barcode
                    Box(
                        modifier = Modifier
                            .size(width = 280.dp, height = 180.dp)
                            .align(Alignment.Center)
                            .border(
                                width = 3.dp,
                                color = frameColor,
                                shape = RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalDivider(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            thickness = 2.dp,
                            color = frameColor
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isPermanentlyDenied) {
                                "Quyền Camera đã bị từ chối vĩnh viễn.\nVui lòng mở Cài đặt và bật quyền Camera."
                            } else {
                                "Cần cấp quyền Camera để quét mã vạch"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (isPermanentlyDenied) {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    context.startActivity(intent)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            }
                        ) {
                            Text(if (isPermanentlyDenied) "Mở Cài đặt" else "Cấp quyền Camera")
                        }
                    }
                }

                // Thanh trên cùng: Nút Đóng + Nhãn loại phiếu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { onDismiss() }
                            .testTag("btn_close_continuous_scanner")
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Cancel,
                            contentDescription = "Đóng",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Đóng",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF1D61E7)
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 2. VÙNG TRẠNG THÁI & NÚT HOÀN TẤT QUÉT
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.32f)
                    .background(Color.Black)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                when (scanStatus) {
                    is ContinuousScanStatus.Success -> {
                        Surface(
                            color = Color(0xFF14532D),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✔ ${scanStatus.message}",
                                color = Color(0xFF86EFAC),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is ContinuousScanStatus.Error -> {
                        Surface(
                            color = Color(0xFF7F1D1D),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚠ ${scanStatus.message}",
                                color = Color(0xFFFCA5A5),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    ContinuousScanStatus.Idle -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Đưa lần lượt các mã vạch vào khung hình.",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Camera giữ nguyên để quét liên tục nhiều mặt hàng khác nhau.",
                                color = Color(0xFFB0B0B0),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("btn_finish_continuous_scan"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1D61E7),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "HOÀN TẤT QUÉT ($totalScannedQty MẶT HÀNG)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

private fun vibrateFeedback(context: Context, isError: Boolean) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } ?: return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        if (isError) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 80, 180), -1))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(if (isError) 350L else 70L)
    }
}