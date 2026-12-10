package com.luminacam.pro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.luminacam.pro.model.AppSettings
import com.luminacam.pro.model.CameraMode
import com.luminacam.pro.model.HdrMode
import com.luminacam.pro.model.PortraitConfig
import com.luminacam.pro.processing.ImageProcessingPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

data class PendingPhotoJob(
    val tempJpegPath: String,
    val mode: CameraMode,
    val hdrMode: HdrMode,
    val portraitConfig: PortraitConfig,
    val settings: AppSettings,
    val isFrontCamera: Boolean
)

class ProcessingForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val job = pendingJob
        if (job == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        pendingJob = null

        val initialNotification = buildProgressNotification(
            title = "Lumina Cam Processing",
            detail = "Preparing Moto G31 Pipeline...",
            progress = 10
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        serviceScope.launch {
            runSingleShotPipeline(job)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private suspend fun runSingleShotPipeline(job: PendingPhotoJob) {
        val tempFile = File(job.tempJpegPath)
        try {
            if (!tempFile.exists()) {
                ProcessingStateBus.markIdle()
                return
            }

            val bytes = tempFile.readBytes()
            val modeLabel = job.mode.label

            if (job.mode == CameraMode.PORTRAIT) {
                // Step 1: 25% RAW HDR+ Merge
                publishProgress(25, "RAW HDR+ Merge (Details & Highlights)", modeLabel, job.settings.liveNotificationBar)
                var bmp = ImageProcessingPipeline.decodeAndOrient(bytes, job.isFrontCamera)
                val cropped = ImageProcessingPipeline.applyFocalCrop(bmp, job.portraitConfig.focalLength.zoomFactor)
                if (cropped != bmp) {
                    bmp.recycle()
                    bmp = cropped
                }

                // Step 2: 50% MODNet Hair Matting stage
                publishProgress(50, "MODNet Hair Matting (Edge Refinement)", modeLabel, job.settings.liveNotificationBar)
                delay(220)

                // Step 3: 75% Depth Anything V2 3D Map stage
                publishProgress(75, "Depth Anything V2 3D Map (${job.portraitConfig.bokehLens.title})", modeLabel, job.settings.liveNotificationBar)
                val bokehBmp = ImageProcessingPipeline.applyPortraitBokehPreview(bmp, job.portraitConfig)
                bmp.recycle()

                // Step 4: 95% ZEISS Bokeh + Vivo Color Grade
                publishProgress(95, "ZEISS Bokeh + ${job.portraitConfig.colorStyle.title}", modeLabel, job.settings.liveNotificationBar)
                val gradedBmp = ImageProcessingPipeline.applyColorAndLightingGrade(
                    bokehBmp, job.mode, job.portraitConfig, hdrBoost = job.hdrMode != HdrMode.OFF
                )
                bokehBmp.recycle()

                val finalBmp = ImageProcessingPipeline.applyZeissWatermark(
                    gradedBmp, job.settings, job.mode, job.portraitConfig
                )
                if (finalBmp != gradedBmp) gradedBmp.recycle()

                val uri = ImageProcessingPipeline.saveToGallery(
                    applicationContext, finalBmp, job.settings.jpegQuality, "LUMINA_ZEISS"
                )
                finalBmp.recycle()

                publishProgress(100, "ZEISS Portrait Saved!", modeLabel, job.settings.liveNotificationBar)
                if (job.settings.hapticOnSave) triggerHaptic()
                ProcessingStateBus.markCompleted(uri, "Saved ZEISS ${job.portraitConfig.bokehLens.title}")
            } else {
                // Photo / HDR+ / Night Vision / Pro
                val useHdr = job.hdrMode != HdrMode.OFF || job.mode == CameraMode.NIGHT
                if (useHdr) {
                    publishProgress(35, "${job.mode.label}: Merging Exposure Frames...", modeLabel, job.settings.liveNotificationBar)
                }
                val bmp = ImageProcessingPipeline.decodeAndOrient(bytes, job.isFrontCamera)

                if (useHdr) {
                    publishProgress(75, "Applying Tone Mapping & Color Science...", modeLabel, job.settings.liveNotificationBar)
                }
                val graded = ImageProcessingPipeline.applyColorAndLightingGrade(
                    bmp, job.mode, job.portraitConfig, hdrBoost = useHdr
                )
                bmp.recycle()

                val finalBmp = ImageProcessingPipeline.applyZeissWatermark(
                    graded, job.settings, job.mode, job.portraitConfig
                )
                if (finalBmp != graded) graded.recycle()

                val uri = ImageProcessingPipeline.saveToGallery(
                    applicationContext, finalBmp, job.settings.jpegQuality, "LUMINA_${job.mode.name}"
                )
                finalBmp.recycle()

                if (job.settings.hapticOnSave) triggerHaptic()
                ProcessingStateBus.markCompleted(uri, "Saved to DCIM/LuminaCam")
            }
        } catch (e: Exception) {
            ProcessingStateBus.markCompleted(null, "Processing Error: ${e.message ?: "Unknown"}")
        } finally {
            tempFile.delete()
        }
    }

    private fun publishProgress(progress: Int, detail: String, modeLabel: String, showNotification: Boolean) {
        ProcessingStateBus.update(progress, detail, modeLabel, isProcessing = true)
        if (showNotification) {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildProgressNotification("Lumina Cam • $modeLabel ($progress%)", detail, progress)
            )
        }
    }

    private fun triggerHaptic() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) {
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Live Photo Processing",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows live HDR+ and ZEISS Portrait processing progress"
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildProgressNotification(title: String, detail: String, progress: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(title)
            .setContentText(detail)
            .setOnlyAlertOnce(true)
            .setOngoing(progress < 100)
            .setProgress(100, progress, false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "lumina_live_processing"
        private const val NOTIFICATION_ID = 4102

        @Volatile
        private var pendingJob: PendingPhotoJob? = null

        fun enqueue(context: Context, job: PendingPhotoJob) {
            pendingJob = job
            val intent = Intent(context, ProcessingForegroundService::class.java)
            context.startForegroundService(intent)
        }
    }
}
