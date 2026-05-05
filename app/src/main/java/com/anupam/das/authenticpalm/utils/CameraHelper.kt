package com.anupam.das.authenticpalm.utils

import android.annotation.SuppressLint
import android.content.Context
import android.util.Size
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.anupam.das.authenticpalm.data.model.CameraAnalysisData
import com.anupam.das.authenticpalm.data.model.CameraType
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException



@Singleton
class CameraHelper @Inject constructor(
    // ✅ Only inject what Hilt can provide
    private val blurDetectionHelper: BlurDetectionHelper
) {
    // Properties...

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    // Start Camera
    @SuppressLint("ClickableViewAccessibility")
    fun startCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        cameraType: CameraType = CameraType.REAR,
        onAnalysisResult: (CameraAnalysisData) -> Unit,
        onCameraReady: (Camera) -> Unit
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()

            val cameraSelector = if (cameraType == CameraType.FRONT) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            // 1. Preview
            val preview = buildPreview(previewView)

            // 2. ImageCapture
            imageCapture = buildImageCapture()

            // 3. ImageAnalysis — create LuminosityAnalyzer here at runtime
            val imageAnalysis = buildImageAnalysis(
                context          = context,
                cameraType       = cameraType,
                onAnalysisResult = onAnalysisResult
            )

            try {
                cameraProvider?.unbindAll()
                camera = cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageCapture,
                    imageAnalysis
                )

                camera?.let { onCameraReady(it) }
                enableAutoFocus()

            } catch (e: Exception) {
                e.printStackTrace()
            }

        }, ContextCompat.getMainExecutor(context))
    }
    // Build Preview
    private fun buildPreview(previewView: PreviewView): Preview {
        return Preview.Builder()
            .setTargetResolution(Size(1280, 720))
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
    }

    // Build ImageCapture
    private fun buildImageCapture(): ImageCapture {
        return ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setTargetResolution(Size(1280, 720))
            .setFlashMode(ImageCapture.FLASH_MODE_AUTO)
            .build()
    }

    // Build ImageAnalysis — creates LuminosityAnalyzer internally
    // ✅ No longer injected — created with runtime params here
    private fun buildImageAnalysis(
        context: Context,
        cameraType: CameraType,
        onAnalysisResult: (CameraAnalysisData) -> Unit
    ): ImageAnalysis {

        // Get device ID at runtime
        val deviceId = android.provider.Settings.Secure.getString(
            context.contentResolver,
            android.provider.Settings.Secure.ANDROID_ID
        ) ?: "unknown"

        // ✅ Create LuminosityAnalyzer here — NOT injected
        val analyzer = LuminosityAnalyzer(
            deviceId         = deviceId,
            cameraType       = cameraType,
            onAnalysisResult = onAnalysisResult
        )

        return ImageAnalysis.Builder()
            .setTargetResolution(Size(640, 480))
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { it.setAnalyzer(cameraExecutor, analyzer) }
    }

    // Auto Focus
    // -------------------------------------------------------

    private fun enableAutoFocus() {
        camera?.cameraControl?.cancelFocusAndMetering()

        val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
        val point   = factory.createPoint(0.5f, 0.5f)

        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        camera?.cameraControl?.startFocusAndMetering(action)
    }

    // Tap to focus
    fun focusAtPoint(
        x: Float,
        y: Float,
        meteringPointFactory: MeteringPointFactory
    ) {
        val meteringPoint = meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(meteringPoint)
            .addPoint(meteringPoint, FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()

        camera?.cameraControl?.startFocusAndMetering(action)
    }

    // -------------------------------------------------------
    // Capture Image — suspending
    // -------------------------------------------------------

    suspend fun captureImage(): ImageProxy = suspendCancellableCoroutine { cont ->
        val capture = imageCapture ?: run {
            cont.resumeWithException(
                IllegalStateException("ImageCapture not initialized")
            )
            return@suspendCancellableCoroutine
        }

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    cont.resume(image)
                }
                override fun onError(exception: ImageCaptureException) {
                    cont.resumeWithException(exception)
                }
            }
        )
    }

    // -------------------------------------------------------
    // Torch / Zoom / Release
    // -------------------------------------------------------

    fun enableTorch(enable: Boolean) {
        camera?.cameraControl?.enableTorch(enable)
    }

    fun setZoom(zoomRatio: Float) {
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }

    fun releaseCamera() {
        cameraProvider?.unbindAll()
        if (!cameraExecutor.isShutdown) {
            cameraExecutor.shutdown()
        }
    }

    fun getCameraInfo(): CameraInfo? = camera?.cameraInfo
}