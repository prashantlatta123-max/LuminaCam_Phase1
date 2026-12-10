package com.luminacam.pro.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.luminacam.pro.model.AppSettings
import com.luminacam.pro.model.AuraFillMode
import com.luminacam.pro.model.CameraMode
import com.luminacam.pro.model.PortraitConfig
import com.luminacam.pro.model.VivoColorStyle
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Phase 1 Processing Engine:
 * - Applies EXIF rotation cleanly
 * - Applies Vivo X200/X300 Color Grading matrices + RAW Lighting & Shadow Tone
 * - Applies optical-style ZEISS Bokeh depth preview (ready for Phase 2 ONNX MODNet + Depth Anything V2 drop-in)
 * - Optional ZEISS-style signature bottom frame watermark
 * - Saves reliably to DCIM/LuminaCam via MediaStore
 */
object ImageProcessingPipeline {

    fun decodeAndOrient(jpegBytes: ByteArray, isFrontCamera: Boolean): Bitmap {
        val rawBitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: throw IllegalStateException("Failed to decode captured JPEG")

        val exif = ExifInterface(ByteArrayInputStream(jpegBytes))
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val matrix = Matrix()
        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees)
        }
        if (isFrontCamera) {
            matrix.postScale(-1f, 1f)
        }

        val oriented = Bitmap.createBitmap(
            rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
        )
        if (oriented != rawBitmap) {
            rawBitmap.recycle()
        }
        return oriented
    }

    fun applyFocalCrop(source: Bitmap, zoomFactor: Float): Bitmap {
        if (zoomFactor <= 1.05f) return source
        val newW = (source.width / zoomFactor).toInt().coerceAtLeast(320)
        val newH = (source.height / zoomFactor).toInt().coerceAtLeast(320)
        val left = (source.width - newW) / 2
        val top = (source.height - newH) / 2
        val cropped = Bitmap.createBitmap(source, left, top, newW, newH)
        val upscaled = Bitmap.createScaledBitmap(cropped, source.width, source.height, true)
        if (cropped != source) cropped.recycle()
        return upscaled
    }

    /**
     * Phase 1 DSLR Bokeh simulation using fast multi-pass downscale blur + smooth radial subject mask.
     * In Phase 2, this radial mask is replaced directly by MODNet Hair Matting + Depth Anything V2 3D map.
     */
    fun applyPortraitBokehPreview(source: Bitmap, config: PortraitConfig): Bitmap {
        val blurStrength = ((16.0f - config.apertureFStop) / 15.05f).coerceIn(0.05f, 1.0f)
        val scaleFactor = (0.18f - (blurStrength * 0.10f)).coerceIn(0.06f, 0.25f)

        val smallW = max(24, (source.width * scaleFactor).toInt())
        val smallH = max(24, (source.height * scaleFactor).toInt())

        val downscaled = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val blurredBg = Bitmap.createScaledBitmap(downscaled, source.width, source.height, true)
        downscaled.recycle()

        val result = blurredBg.copy(Bitmap.Config.ARGB_8888, true)
        blurredBg.recycle()

        val canvas = Canvas(result)
        val cx = source.width * 0.5f
        val cy = source.height * 0.44f
        val focusRadius = min(source.width, source.height) * (0.34f + (config.apertureFStop / 40f))

        // Mask sharp subject smoothly over optical bokeh background
        val maskBitmap = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBitmap)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        maskPaint.shader = RadialGradient(
            cx, cy, focusRadius * 1.45f,
            intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
            floatArrayOf(0.0f, 0.58f, 1.0f),
            Shader.TileMode.CLAMP
        )
        maskCanvas.drawRect(0f, 0f, source.width.toFloat(), source.height.toFloat(), maskPaint)

        val composedSubject = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val compCanvas = Canvas(composedSubject)
        compCanvas.drawBitmap(source, 0f, 0f, null)
        val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        }
        compCanvas.drawBitmap(maskBitmap, 0f, 0f, xferPaint)
        maskBitmap.recycle()

        canvas.drawBitmap(composedSubject, 0f, 0f, null)
        composedSubject.recycle()

        // Optional Anamorphic Cine-Flare streak
        if (config.cineFlareEnabled) {
            val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val flareY = source.height * 0.30f
            flarePaint.shader = android.graphics.LinearGradient(
                0f, flareY, source.width.toFloat(), flareY,
                intArrayOf(Color.TRANSPARENT, Color.argb(115, 79, 195, 247), Color.argb(165, 220, 245, 255), Color.argb(115, 79, 195, 247), Color.TRANSPARENT),
                floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                0f,
                flareY - source.height * 0.012f,
                source.width.toFloat(),
                flareY + source.height * 0.012f,
                flarePaint
            )
        }

        return result
    }

    fun applyColorAndLightingGrade(
        source: Bitmap,
        mode: CameraMode,
        config: PortraitConfig,
        hdrBoost: Boolean
    ): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val cm = ColorMatrix()

        // 1. Style color grading
        val styleMatrix = buildStyleMatrix(config.colorStyle)
        cm.postConcat(styleMatrix)

        // 2. HDR+ / Night Vision local contrast & luminance lift
        if (hdrBoost || mode == CameraMode.NIGHT) {
            val contrast = if (config.rawLighting) 1.06f else 1.12f
            val brightness = if (mode == CameraMode.NIGHT) 18f else 6f
            val t = (-0.5f * contrast + 0.5f) * 255f + brightness
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, t,
                        0f, contrast, 0f, 0f, t,
                        0f, 0f, contrast, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 3. Shadow Tone adjustment (-15 to +15 lift)
        val shadowOffset = (config.shadowTone - 0.5f) * 26f
        if (shadowOffset != 0f) {
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, shadowOffset,
                        0f, 1f, 0f, 0f, shadowOffset,
                        0f, 0f, 1f, 0f, shadowOffset,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 4. Aura Light fill tint
        when (config.auraFill) {
            AuraFillMode.WARM -> cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.06f, 0f, 0f, 0f, 6f,
                        0f, 1.02f, 0f, 0f, 2f,
                        0f, 0f, 0.94f, 0f, -4f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            AuraFillMode.COOL -> cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.95f, 0f, 0f, 0f, -4f,
                        0f, 1.01f, 0f, 0f, 2f,
                        0f, 0f, 1.08f, 0f, 8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            AuraFillMode.OFF -> Unit
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun buildStyleMatrix(style: VivoColorStyle): ColorMatrix {
        val m = ColorMatrix()
        when (style) {
            VivoColorStyle.ZEISS_NATURAL -> m.setSaturation(1.02f)
            VivoColorStyle.VIVID -> m.setSaturation(1.28f)
            VivoColorStyle.TEXTURED -> {
                m.setSaturation(0.92f)
                m.postConcat(contrastMatrix(1.16f, -8f))
            }
            VivoColorStyle.CLASSIC_BW -> {
                m.setSaturation(0f)
                m.postConcat(contrastMatrix(1.18f, -6f))
            }
            VivoColorStyle.NEGATIVE_FILM -> {
                m.setSaturation(0.88f)
                m.postConcat(tintMatrix(1.04f, 1.01f, 0.96f, 6f, 4f, 10f))
            }
            VivoColorStyle.POSITIVE_FILM -> {
                m.setSaturation(1.18f)
                m.postConcat(contrastMatrix(1.12f, -4f))
            }
            VivoColorStyle.CLEAR_BLUE -> m.postConcat(tintMatrix(0.95f, 1.02f, 1.10f, -2f, 4f, 12f))
            VivoColorStyle.COLD_WHITE -> {
                m.setSaturation(0.86f)
                m.postConcat(tintMatrix(0.98f, 1.01f, 1.06f, 10f, 10f, 14f))
            }
            VivoColorStyle.FILM_STYLE -> {
                m.setSaturation(0.95f)
                m.postConcat(tintMatrix(1.06f, 1.02f, 0.92f, 4f, 2f, -4f))
            }
            VivoColorStyle.NEON_800T -> m.postConcat(tintMatrix(0.96f, 1.04f, 1.14f, -4f, 6f, 16f))
            VivoColorStyle.COLD_FLASH_CCD -> m.postConcat(tintMatrix(0.96f, 1.02f, 1.09f, 8f, 10f, 14f))
            VivoColorStyle.WARM_FLASH_CCD -> m.postConcat(tintMatrix(1.10f, 1.03f, 0.90f, 8f, 4f, -6f))
            VivoColorStyle.FRESH_CC -> {
                m.setSaturation(1.10f)
                m.postConcat(tintMatrix(1.00f, 1.04f, 1.02f, 4f, 6f, 4f))
            }
            VivoColorStyle.VINTAGE_NC -> {
                m.setSaturation(0.82f)
                m.postConcat(tintMatrix(1.08f, 1.02f, 0.88f, 10f, 6f, -6f))
            }
            VivoColorStyle.CLEAR_NH -> {
                m.setSaturation(1.06f)
                m.postConcat(contrastMatrix(1.08f, 4f))
            }
            VivoColorStyle.WEDDING_PROSECCO -> m.postConcat(tintMatrix(1.08f, 1.03f, 0.95f, 8f, 5f, 2f))
            VivoColorStyle.WEDDING_NEO_RETRO -> {
                m.setSaturation(0.94f)
                m.postConcat(tintMatrix(1.09f, 1.00f, 0.91f, 6f, 2f, -4f))
            }
            VivoColorStyle.WEDDING_PASTELS -> {
                m.setSaturation(0.90f)
                m.postConcat(tintMatrix(1.03f, 1.02f, 1.03f, 12f, 10f, 10f))
            }
            VivoColorStyle.FIREWORKS -> {
                m.setSaturation(1.32f)
                m.postConcat(contrastMatrix(1.18f, -10f))
            }
            VivoColorStyle.BLACK_GOLD -> {
                m.setSaturation(0.65f)
                m.postConcat(tintMatrix(1.14f, 1.02f, 0.78f, 0f, -4f, -14f))
            }
            VivoColorStyle.CYBERPUNK -> {
                m.setSaturation(1.30f)
                m.postConcat(tintMatrix(1.08f, 0.94f, 1.18f, 4f, -4f, 14f))
            }
            VivoColorStyle.SPRING_FRESH -> m.postConcat(tintMatrix(1.02f, 1.07f, 0.99f, 4f, 8f, 4f))
            VivoColorStyle.SUMMER_GOLDEN -> m.postConcat(tintMatrix(1.12f, 1.04f, 0.88f, 10f, 6f, -8f))
            VivoColorStyle.AUTUMN_WARM -> m.postConcat(tintMatrix(1.14f, 1.00f, 0.84f, 8f, 2f, -10f))
            VivoColorStyle.WINTER_COOL -> m.postConcat(tintMatrix(0.92f, 1.00f, 1.12f, -2f, 4f, 12f))
        }
        return m
    }

    private fun contrastMatrix(contrast: Float, shift: Float): ColorMatrix {
        val t = (-0.5f * contrast + 0.5f) * 255f + shift
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t,
                0f, contrast, 0f, 0f, t,
                0f, 0f, contrast, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun tintMatrix(r: Float, g: Float, b: Float, tr: Float, tg: Float, tb: Float): ColorMatrix {
        return ColorMatrix(
            floatArrayOf(
                r, 0f, 0f, 0f, tr,
                0f, g, 0f, 0f, tg,
                0f, 0f, b, 0f, tb,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    fun applyZeissWatermark(
        source: Bitmap,
        settings: AppSettings,
        mode: CameraMode,
        config: PortraitConfig
    ): Bitmap {
        if (!settings.zeissWatermark) return source

        val footerHeight = (source.height * 0.085f).toInt().coerceAtLeast(110)
        val framed = Bitmap.createBitmap(
            source.width,
            source.height + footerHeight,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(framed)
        canvas.drawColor(Color.parseColor("#161712"))
        canvas.drawBitmap(source, 0f, 0f, null)

        val padX = source.width * 0.045f
        val centerY = source.height + footerHeight * 0.54f

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = footerHeight * 0.29f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("${settings.watermarkBrandName}  |  ZEISS Optics", padX, centerY - footerHeight * 0.06f, brandPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C5CD72")
            textSize = footerHeight * 0.19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val lensMeta = if (mode == CameraMode.PORTRAIT) {
            "${config.focalLength.mmLabel}  •  f/${String.format(Locale.US, "%.1f", config.apertureFStop)}  •  ${config.bokehLens.title}  •  ${config.colorStyle.title}"
        } else {
            "${mode.label}  •  HDR+ Engine  •  Moto G31"
        }
        canvas.drawText(lensMeta, padX, centerY + footerHeight * 0.24f, subPaint)

        // Small ZEISS-inspired blue badge on right
        val badgeSize = footerHeight * 0.48f
        val badgeRect = RectF(
            source.width - padX - badgeSize,
            source.height + (footerHeight - badgeSize) / 2f,
            source.width - padX,
            source.height + (footerHeight + badgeSize) / 2f
        )
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1976D2")
        }
        canvas.drawRoundRect(badgeRect, badgeSize * 0.18f, badgeSize * 0.18f, badgePaint)

        val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = badgeSize * 0.28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("ZEISS", badgeRect.centerX(), badgeRect.centerY() + zPaint.textSize * 0.35f, zPaint)

        return framed
    }

    fun saveToGallery(context: Context, bitmap: Bitmap, quality: Int, prefix: String): Uri? {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filename = "${prefix}_${timestamp}.jpg"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/LuminaCam")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(75, 100), out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                "LuminaCam"
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, filename)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(75, 100), out)
            }
            Uri.fromFile(file)
        }
    }
}
