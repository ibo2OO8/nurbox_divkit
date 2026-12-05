package com.ibrohimapk3.nurbox_divkit

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/** Макет: окно камеры 329×404 (отношение сторон), отступы по 20 dp, скругление 16 dp. */
private const val CAMERA_ASPECT = 329f / 404f

/** Высота шапки без статус-бара: кнопки, заголовок, подзаголовок и нижний отступ. */
private val HEADER_BODY_HEIGHT = 141.dp

/**
 * Экран сканирования. Весь UI — три карточки DivKit:
 *  - a03_header: белая шапка (кнопки, заголовок, подзаголовок);
 *  - a03_frame: прозрачный слой с жёлтыми уголками поверх окна камеры;
 *  - a03_footer: белый низ (подсказка и кнопка ручного ввода).
 * Нативно только окно камеры и распознавание QR, оно лежит между шапкой и низом.
 *
 * [onAction] получает nurbox://-действия из карточек (назад, помощь, ручной ввод).
 * [onCode] вызывается один раз с содержимым найденного QR-кода.
 */
@Composable
fun ScanQrScreen(
    onAction: (Uri) -> Unit,
    onCode: (String) -> Unit,
) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCamera = granted }
    LaunchedEffect(Unit) {
        if (!hasCamera) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Высота шапки = статус-бар + тело шапки, чтобы окно камеры начиналось ровно под ней
    val headerHeight = with(LocalDensity.current) {
        WindowInsets.statusBars.getTop(this).toDp()
    } + HEADER_BODY_HEIGHT

    Column(modifier = Modifier.fillMaxSize()) {
        DivCard(
            asset = "a03_header",
            onAction = onAction,
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .aspectRatio(CAMERA_ASPECT)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF1F2F5)),
        ) {
            if (hasCamera) {
                CameraPreview(onCode = onCode, modifier = Modifier.fillMaxSize())
            }
            DivCard(
                asset = "a03_frame",
                onAction = onAction,
                modifier = Modifier.fillMaxSize(),
            )
        }

        DivCard(
            asset = "a03_footer",
            onAction = onAction,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

/**
 * Живое изображение с задней камеры и распознавание QR через ML Kit.
 * Анализ идёт в отдельном потоке, как только код найден, вызывается [onCode] один раз.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreview(onCode: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCode by rememberUpdatedState(onCode)
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val scanner = BarcodeScanning.getClient(
                    BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                        .build()
                )

                var found = false
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null || found) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val input = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees,
                    )
                    scanner.process(input)
                        .addOnSuccessListener { barcodes ->
                            val value = barcodes.firstNotNullOfOrNull { it.rawValue }
                            if (value != null && !found) {
                                found = true
                                currentOnCode(value)
                            }
                        }
                        .addOnCompleteListener { imageProxy.close() }
                }

                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )

    DisposableEffect(Unit) {
        onDispose {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                { future.get().unbindAll() },
                ContextCompat.getMainExecutor(context),
            )
            analysisExecutor.shutdown()
        }
    }
}
