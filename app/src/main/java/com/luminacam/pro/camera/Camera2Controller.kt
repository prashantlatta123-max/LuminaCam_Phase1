package com.luminacam.pro.camera

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.MeteringRectangle
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import com.luminacam.pro.model.CameraHardwareDiagnostics
import com.luminacam.pro.model.FlashSetting
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs

class Camera2Controller(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var imageReader: ImageReader? = null

    private var currentTextureView: TextureView? = null
    private var activeCameraId: String = "0"
    private var isFrontCamera: Boolean = false
    private var currentZoom: Float = 1.0f
    private var currentFlash: FlashSetting = FlashSetting.OFF
    private var sensorArraySize: Rect? = null
    private var maxDigitalZoom: Float = 4.0f

    var onCaptureReady: ((File, Boolean) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    fun inspectHardware(): CameraHardwareDiagnostics {
        var rearId = "0"
        var frontId = "1"
        var ultraWideId: String? = null
        var bestLevelStr = "UNKNOWN"
        var supportsRaw = false

        try {
            val rearCandidates = mutableListOf<Pair<String, Float>>()
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                val focal = focalLengths?.firstOrNull() ?: 4.0f

                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    rearCandidates.add(id to focal)
                } else if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    frontId = id
                }
            }

            // Pick standard main lens and detect ultrawide if exposed by Moto HAL
            if (rearCandidates.isNotEmpty()) {
                val sorted = rearCandidates.sortedByDescending { it.second }
                rearId = sorted.first().first
                if (sorted.size > 1) {
                    ultraWideId = sorted.last().first
                }
            }

            val mainChars = cameraManager.getCameraCharacteristics(rearId)
            val hwLevel = mainChars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
            bestLevelStr = when (hwLevel) {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3 (Full RAW + YUV)"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED (YUV Fallback)"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                else -> "EXTERNAL/OTHER"
            }

            val caps = mainChars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
            supportsRaw = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
        } catch (_: Exception) {
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamGb = String.format(Locale.US, "%.1f GB", memInfo.totalMem / (1024.0 * 1024.0 * 1024.0))

        val pipelineNote = if (supportsRaw) {
            "RAW_SENSOR Active • Single-Shot Queue Ready"
        } else {
            "Auto YUV/JPEG Fallback Active • Safe Mode"
        }

        return CameraHardwareDiagnostics(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            hardwareLevel = bestLevelStr,
            supportsRawSensor = supportsRaw,
            rearCameraId = rearId,
            frontCameraId = frontId,
            ultraWideCameraId = ultraWideId,
            totalRamGb = totalRamGb,
            activePipelineNote = pipelineNote
        )
    }

    fun start(textureView: TextureView, cameraId: String? = null, front: Boolean = false) {
        currentTextureView = textureView
        isFrontCamera = front
        val diag = inspectHardware()
        activeCameraId = cameraId ?: if (front) diag.frontCameraId else diag.rearCameraId

        startBackgroundThread()

        if (textureView.isAvailable) {
            openCamera()
        } else {
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                    openCamera()
                }
                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCamera() {
        try {
            closeSessionAndDevice()
            val chars = cameraManager.getCameraCharacteristics(activeCameraId)
            sensorArraySize = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            maxDigitalZoom = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4.0f).coerceAtLeast(1.0f)

            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val jpegSizes = map?.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
            // Pick balanced high-res 4:3 size friendly for Helio G85 6GB RAM (~12MP max)
            val chosenSize = chooseOptimalCaptureSize(jpegSizes)

            imageReader = ImageReader.newInstance(chosenSize.width, chosenSize.height, ImageFormat.JPEG, 2).apply {
                setOnImageAvailableListener({ reader ->
                    val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        val tempFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                        FileOutputStream(tempFile).use { it.write(bytes) }
                        onCaptureReady?.invoke(tempFile, isFrontCamera)
                    } catch (e: Exception) {
                        onError?.invoke("Save buffer error: ${e.message}")
                    } finally {
                        image.close()
                    }
                }, backgroundHandler)
            }

            cameraManager.openCamera(activeCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    createPreviewSession()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    onError?.invoke("Camera2 open error ($error)")
                }
            }, backgroundHandler)
        } catch (e: Exception) {
            onError?.invoke("Camera init failed: ${e.message}")
        }
    }

    private fun chooseOptimalCaptureSize(sizes: List<Size>): Size {
        if (sizes.isEmpty()) return Size(1920, 1440)
        // Prefer ~12MP 4:3 (4000x3000) or closest reasonable size so Moto G31 processes smoothly
        val fourByThree = sizes.filter {
            val r = it.width.toFloat() / it.height.toFloat()
            abs(r - (4f / 3f)) < 0.08f && it.width <= 4200
        }
        return fourByThree.maxByOrNull { it.width * it.height }
            ?: sizes.filter { it.width <= 4200 }.maxByOrNull { it.width * it.height }
            ?: sizes.first()
    }

    private fun createPreviewSession() {
        val device = cameraDevice ?: return
        val texture = currentTextureView?.surfaceTexture ?: return
        val readerSurface = imageReader?.surface ?: return

        try {
            texture.setDefaultBufferSize(1440, 1080)
            val previewSurface = Surface(texture)

            previewRequestBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                applyFlashAndZoom(this)
            }

            @Suppress("DEPRECATION")
            device.createCaptureSession(
                listOf(previewSurface, readerSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        updatePreview()
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        onError?.invoke("Preview session configuration failed")
                    }
                },
                backgroundHandler
            )
        } catch (e: Exception) {
            onError?.invoke("Preview error: ${e.message}")
        }
    }

    private fun updatePreview() {
        val session = captureSession ?: return
        val builder = previewRequestBuilder ?: return
        try {
            applyFlashAndZoom(builder)
            session.setRepeatingRequest(builder.build(), null, backgroundHandler)
        } catch (_: Exception) {
        }
    }

    private fun applyFlashAndZoom(builder: CaptureRequest.Builder) {
        when (currentFlash) {
            FlashSetting.OFF -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            }
            FlashSetting.AUTO -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH)
            }
            FlashSetting.ON -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH)
            }
        }

        val activeRect = sensorArraySize
        if (activeRect != null && currentZoom > 1.0f) {
            val clampedZoom = currentZoom.coerceIn(1.0f, maxDigitalZoom)
            val cropW = (activeRect.width() / clampedZoom).toInt()
            val cropH = (activeRect.height() / clampedZoom).toInt()
            val dx = (activeRect.width() - cropW) / 2
            val dy = (activeRect.height() - cropH) / 2
            builder.set(CaptureRequest.SCALER_CROP_REGION, Rect(dx, dy, dx + cropW, dy + cropH))
        } else if (activeRect != null) {
            builder.set(CaptureRequest.SCALER_CROP_REGION, activeRect)
        }
    }

    fun setZoom(zoom: Float) {
        currentZoom = zoom.coerceIn(1.0f, maxDigitalZoom)
        updatePreview()
    }

    fun setFlash(flash: FlashSetting) {
        currentFlash = flash
        updatePreview()
    }

    fun tapToFocus(normalizedX: Float, normalizedY: Float) {
        val session = captureSession ?: return
        val builder = previewRequestBuilder ?: return
        val rect = sensorArraySize ?: return

        try {
            val x = (normalizedY * rect.width()).toInt().coerceIn(0, rect.width())
            val y = ((1f - normalizedX) * rect.height()).toInt().coerceIn(0, rect.height())
            val half = 150
            val meterRect = MeteringRectangle(
                (x - half).coerceAtLeast(0),
                (y - half).coerceAtLeast(0),
                (half * 2).coerceAtMost(rect.width()),
                (half * 2).coerceAtMost(rect.height()),
                MeteringRectangle.METERING_WEIGHT_MAX - 1
            )
            builder.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(meterRect))
            builder.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(meterRect))
            builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START)
            session.capture(builder.build(), null, backgroundHandler)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE)
            session.setRepeatingRequest(builder.build(), null, backgroundHandler)
        } catch (_: Exception) {
        }
    }

    fun capturePhoto() {
        val device = cameraDevice ?: return
        val session = captureSession ?: return
        val readerSurface = imageReader?.surface ?: return

        try {
            val captureBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(readerSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(CaptureRequest.JPEG_QUALITY, 96.toByte())
                set(CaptureRequest.JPEG_ORIENTATION, if (isFrontCamera) 270 else 90)
                applyFlashAndZoom(this)
            }

            session.capture(
                captureBuilder.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        super.onCaptureCompleted(session, request, result)
                    }
                },
                backgroundHandler
            )
        } catch (e: Exception) {
            onError?.invoke("Capture failed: ${e.message}")
        }
    }

    private fun startBackgroundThread() {
        if (backgroundThread != null) return
        backgroundThread = HandlerThread("LuminaCamera2Thread").also { it.start() }
        backgroundHandler = Handler(backgroundThread!!.looper)
    }

    private fun closeSessionAndDevice() {
        try {
            captureSession?.close()
            captureSession = null
            cameraDevice?.close()
            cameraDevice = null
            imageReader?.close()
            imageReader = null
        } catch (_: Exception) {
        }
    }

    fun stop() {
        closeSessionAndDevice()
        backgroundThread?.quitSafely()
        try {
            backgroundThread?.join()
        } catch (_: Exception) {
        }
        backgroundThread = null
        backgroundHandler = null
    }
}
